package io.lolae.api.crm;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallAnalysis.ActionItem;
import io.lolae.api.analysis.CallAnalysis.Participant;
import io.lolae.api.analysis.Party;
import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.crm.CrmActionRequest.Candidate;
import io.lolae.api.crm.CrmProvider.CrmObject;
import io.lolae.api.crm.CrmProvider.CrmObjectType;
import io.lolae.api.crm.CrmProvider.StageOption;
import io.lolae.api.crm.domain.CrmChange;
import io.lolae.api.crm.domain.CrmChangeKind;
import io.lolae.api.crm.domain.CrmProposal;
import io.lolae.api.crm.domain.CrmProposalRepository;
import io.lolae.api.crm.domain.CrmProposalStatus;
import io.lolae.api.crm.domain.CrmTaskDraft;
import io.lolae.api.crm.domain.MatchedBy;
import io.lolae.api.prospect.domain.Contact;
import io.lolae.api.prospect.domain.Deltas;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.run.domain.ProvidedContact;
import io.lolae.api.run.domain.Run;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Turns a completed run into a proposed set of CRM changes and, on approval, writes them. Nothing here
 * touches the CRM autonomously: the pipeline only ever creates a {@link CrmProposal}; the write happens in
 * {@link #apply} when a user confirms. When no CRM is connected every read here is a cheap no-op.
 */
@Service
public class CrmSyncService {

    private static final Logger log = LoggerFactory.getLogger(CrmSyncService.class);
    private static final String PROVIDER = "HUBSPOT";

    private static final int DEFAULT_DUE_BUSINESS_DAYS = 3;
    private static final Set<String> FIRST_PERSON =
            Set.of("i", "we", "us", "our", "ours", "me", "my", "rep", "sales", "ae");

    private final CrmProviders providers;
    private final CrmProposalRepository proposals;
    private final CrmSummaryAgent summaryAgent;
    private final CrmActionAgent actionAgent;
    private final CrmProperties properties;
    private final Clock clock;

    public CrmSyncService(CrmProviders providers, CrmProposalRepository proposals,
                          CrmSummaryAgent summaryAgent, CrmActionAgent actionAgent,
                          CrmProperties properties, Clock clock) {
        this.providers = providers;
        this.proposals = proposals;
        this.summaryAgent = summaryAgent;
        this.actionAgent = actionAgent;
        this.properties = properties;
        this.clock = clock;
    }

    public boolean isConnected(UUID accountId) {
        return providers.forAccount(accountId).isPresent();
    }

    /** Resolve the CRM object this run should sync into: by attendee email first, then by company. */
    public Optional<CrmTarget> resolveTarget(Run run, Prospect prospect) {
        Optional<CrmProvider> maybe = providers.forAccount(run.getAccountId());
        if (maybe.isEmpty() || prospect == null) {
            return Optional.empty();
        }
        CrmProvider provider = maybe.get();

        for (String email : lookupEmails(run)) {
            Optional<CrmObject> contact = provider.findContactByEmail(email);
            if (contact.isPresent()) {
                return Optional.of(new CrmTarget(contact.get(), MatchedBy.EMAIL, email));
            }
        }

        MatchedBy how = null;
        CrmObject company = null;
        for (String domain : prospect.getDomains()) {
            Optional<CrmObject> match = provider.findCompanyByDomain(domain);
            if (match.isPresent()) {
                company = match.get();
                how = MatchedBy.COMPANY_DOMAIN;
                break;
            }
        }
        if (company == null && prospect.getName() != null && !prospect.getName().isBlank()) {
            Optional<CrmObject> match = provider.findCompanyByName(prospect.getName());
            if (match.isPresent()) {
                company = match.get();
                how = MatchedBy.COMPANY_NAME;
            }
        }
        if (company == null) {
            return Optional.empty();
        }

        Optional<CrmObject> contact = narrowToContact(provider, company, prospect, run);
        if (contact.isPresent()) {
            return Optional.of(new CrmTarget(contact.get(), how, contact.get().property("email")));
        }
        return Optional.of(new CrmTarget(company, how, null));
    }

    /** The vendor-neutral slice the Backlog/Briefing agents may weave in; null when there's nothing useful. */
    public CrmContext toContext(CrmTarget target, Prospect prospect) {
        if (target == null) {
            return null;
        }
        CrmObject object = target.object();
        String prospectName = prospect == null ? null : prospect.getName();
        CrmContext context = object.type() == CrmObjectType.CONTACT
                ? new CrmContext(orNull(object.property("company"), prospectName), object.label(),
                        object.property("jobtitle"))
                : new CrmContext(orNull(object.property("name"), prospectName), null, null);
        return context.isEmpty() ? null : context;
    }

    /**
     * Build and persist the proposal for this run. Returns empty when there is nothing to propose (no target,
     * no changes, or a proposal already exists for this run — Pub/Sub redelivery must not create a second).
     */
    @Transactional
    public Optional<CrmProposal> propose(Run run, CallAnalysis analysis, Deltas deltas, Prospect prospect,
                                         CrmTarget target) {
        if (target == null || analysis == null || prospect == null) {
            return Optional.empty();
        }
        if (proposals.findByRunId(run.getId()).isPresent()) {
            log.info("run={} crm proposal already exists — skipping redelivered proposal", run.getId());
            return Optional.empty();
        }
        CrmProvider provider = providers.forAccount(run.getAccountId()).orElse(null);
        if (provider == null) {
            return Optional.empty();
        }

        List<CrmChange> changes = changes(provider, target, analysis, deltas, prospect);
        if (changes.isEmpty()) {
            return Optional.empty();
        }

        CrmObject object = target.object();
        CrmProposal proposal = new CrmProposal()
                .setAccountId(run.getAccountId())
                .setRunId(run.getId())
                .setProspectId(prospect.getId())
                .setProvider(PROVIDER)
                .setObjectType(object.type())
                .setExternalObjectId(object.id())
                .setResolvedObjectLabel(object.label())
                .setContactEmail(target.contactEmail())
                .setMatchedBy(target.matchedBy())
                .setStatus(CrmProposalStatus.PROPOSED)
                .setChanges(changes)
                .setCreatedByUserId(run.getCreatedByUserId());
        return Optional.of(proposals.save(proposal));
    }

    @Transactional(readOnly = true)
    public List<CrmProposal> pending(UUID accountId) {
        if (accountId == null) {
            return List.of();
        }
        return proposals.findByAccountIdAndStatusOrderByCreatedAtAsc(accountId, CrmProposalStatus.PROPOSED);
    }

    @Transactional
    public CrmProposal apply(UUID proposalId, List<String> selectedKeys, UUID accountId, UUID resolvedByUserId) {
        CrmProposal proposal = load(proposalId, accountId);
        CrmProvider provider = providers.forAccount(accountId)
                .orElseThrow(() -> new BadRequestException("No CRM is connected for this account"));

        Set<String> selected = selectedKeys == null || selectedKeys.isEmpty()
                ? proposal.getChanges().stream().map(CrmChange::key).collect(java.util.stream.Collectors.toSet())
                : new LinkedHashSet<>(selectedKeys);
        Map<String, String> writes = new LinkedHashMap<>();
        List<CrmTaskDraft> tasks = new ArrayList<>();
        for (CrmChange change : proposal.getChanges()) {
            if (!selected.contains(change.key())) {
                continue;
            }
            if (change.kind() == CrmChangeKind.TASK_CREATE) {
                if (change.task() != null) {
                    tasks.add(change.task());
                }
            } else {
                writes.put(change.field(), change.proposedValue());
            }
        }
        if (writes.isEmpty() && tasks.isEmpty()) {
            throw new BadRequestException("No changes selected to apply");
        }

        if (!writes.isEmpty()) {
            provider.updateObject(proposal.getObjectType(), proposal.getExternalObjectId(), writes);
        }
        for (CrmTaskDraft task : tasks) {
            provider.createTask(task, proposal.getObjectType(), proposal.getExternalObjectId());
        }
        log.info("crm proposal={} applied fields={} tasks={} object={}", proposalId, writes.keySet(),
                tasks.size(), proposal.getExternalObjectId());
        return proposals.save(proposal.setStatus(CrmProposalStatus.APPLIED).setResolvedByUserId(resolvedByUserId));
    }

    @Transactional
    public CrmProposal reject(UUID proposalId, UUID accountId, UUID resolvedByUserId) {
        CrmProposal proposal = load(proposalId, accountId);
        return proposals.save(proposal.setStatus(CrmProposalStatus.REJECTED).setResolvedByUserId(resolvedByUserId));
    }

    private CrmProposal load(UUID proposalId, UUID accountId) {
        CrmProposal proposal = proposals.findByIdAndAccountId(proposalId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("CRM proposal not found: " + proposalId));
        if (proposal.getStatus() != CrmProposalStatus.PROPOSED) {
            throw new BadRequestException("CRM proposal already " + proposal.getStatus().name().toLowerCase(Locale.ROOT));
        }
        return proposal;
    }

    private List<CrmChange> changes(CrmProvider provider, CrmTarget target, CallAnalysis analysis,
                                    Deltas deltas, Prospect prospect) {
        CrmObject object = target.object();
        String summaryProp = properties.summaryPropertyName();
        List<CrmChange> changes = new ArrayList<>();

        String existingSummary = object.property(summaryProp);
        String proposedSummary = summaryAgent
                .invoke(new CrmSummaryRequest(existingSummary, analysis, prospect, deltas)).summary();
        if (proposedSummary != null && !proposedSummary.isBlank() && !proposedSummary.equals(existingSummary)) {
            CrmChangeKind kind = existingSummary == null || existingSummary.isBlank()
                    ? CrmChangeKind.SUMMARY_ADD : CrmChangeKind.SUMMARY_UPDATE;
            changes.add(new CrmChange(summaryProp, summaryProp, "Lolae Summary", kind,
                    existingSummary, proposedSummary));
        }

        for (FieldFill fill : fieldFills(object, prospect)) {
            String current = object.property(fill.field());
            if ((current == null || current.isBlank()) && fill.value() != null && !fill.value().isBlank()) {
                changes.add(new CrmChange(fill.field(), fill.field(), fill.label(), CrmChangeKind.FIELD_FILL,
                        current, fill.value()));
            }
        }

        addActionChanges(changes, provider, object, analysis, deltas);
        return changes;
    }

    /**
     * Fold in the agent-decided lifecycle advance and tasks. Guarded on its own so a failure here (a model
     * outage, a HubSpot read error) never loses the summary/field proposal already built above — it just
     * omits these extras, keeping with the fleet's skip-and-log discipline.
     */
    private void addActionChanges(List<CrmChange> changes, CrmProvider provider, CrmObject object,
                                  CallAnalysis analysis, Deltas deltas) {
        try {
            List<Candidate> candidates = repActionItems(analysis);
            String currentValue = object.property("lifecyclestage");
            StageOption current = null;
            List<StageOption> allowed = List.of();
            try {
                List<StageOption> stages = provider.lifecycleStages(object.type());
                current = stages.stream().filter(s -> s.value().equals(currentValue)).findFirst().orElse(null);
                allowed = forwardStages(stages, current);
            } catch (Throwable t) {
                // A lifecycle read failure must not also drop the task proposals below.
                log.warn("crm lifecycle stages unavailable reason={}", t.toString());
            }
            if (allowed.isEmpty() && candidates.isEmpty()) {
                return;
            }

            CrmActionDraft draft = actionAgent.invoke(new CrmActionRequest(
                    current == null ? currentValue : current.label(), allowed,
                    analysis.dealHealth(), deltas, candidates));

            StageOption chosen = validTarget(draft.lifecycleStage(), allowed);
            if (chosen != null && !chosen.value().equals(currentValue)) {
                String currentLabel = current == null ? orUnknownLabel(currentValue) : current.label();
                changes.add(new CrmChange("lifecyclestage", "lifecyclestage",
                        "Lifecycle stage: " + currentLabel + " → " + chosen.label(),
                        CrmChangeKind.LIFECYCLE_UPDATE, currentValue, chosen.value()));
            }

            String ownerId = object.property("hubspot_owner_id");
            int index = 0;
            for (CrmActionDraft.Task task : draft.tasks()) {
                if (task == null || task.title() == null || task.title().isBlank()) {
                    continue;
                }
                CrmTaskDraft draftTask = new CrmTaskDraft(task.title().strip(), blankToNull(task.body()),
                        dueDate(task.dueHint()), priority(task.priority()), ownerId);
                changes.add(new CrmChange("task:" + index++, null, "Task: " + draftTask.title(),
                        CrmChangeKind.TASK_CREATE, null, draftTask.title(), draftTask));
            }
        } catch (Throwable t) {
            log.warn("crm action step skipped reason={}", t.toString());
        }
    }

    /** Stages strictly ahead of the record's current position; empty when the current stage is unknown so a
     * record we cannot place in the funnel is never advanced (never guess a move, FR-1.7 spirit). */
    private List<StageOption> forwardStages(List<StageOption> stages, StageOption current) {
        if (current == null) {
            return List.of();
        }
        List<StageOption> forward = new ArrayList<>();
        for (StageOption stage : stages) {
            if (stage.displayOrder() > current.displayOrder()) {
                forward.add(stage);
            }
        }
        return forward;
    }

    private StageOption validTarget(String value, List<StageOption> allowed) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return allowed.stream().filter(s -> s.value().equals(value)).findFirst().orElse(null);
    }

    private List<Candidate> repActionItems(CallAnalysis analysis) {
        Set<String> us = new LinkedHashSet<>();
        Set<String> them = new LinkedHashSet<>();
        for (Participant p : analysis.participants()) {
            if (p.name() == null || p.name().isBlank()) {
                continue;
            }
            (p.side() == Party.US ? us : them).add(normalize(p.name()));
        }
        List<Candidate> candidates = new ArrayList<>();
        for (ActionItem item : analysis.actionItems()) {
            if (item.task() != null && !item.task().isBlank() && repOwned(item.owner(), us, them)) {
                candidates.add(new Candidate(item.task().strip(), item.dueHint()));
            }
        }
        return candidates;
    }

    /** An action item is the rep's when its owner is us-side, first-person, or unattributed; only a clear
     * match to the prospect side excludes it. */
    private boolean repOwned(String owner, Set<String> us, Set<String> them) {
        if (owner == null || owner.isBlank()) {
            return true;
        }
        String normalized = normalize(owner);
        for (String word : normalized.split("[^a-z0-9]+")) {
            if (FIRST_PERSON.contains(word)) {
                return true;
            }
        }
        if (us.stream().anyMatch(name -> normalized.contains(name) || name.contains(normalized))) {
            return true;
        }
        if (them.stream().anyMatch(name -> normalized.contains(name) || name.contains(normalized))) {
            return false;
        }
        return true;
    }

    private Instant dueDate(String hint) {
        LocalDate today = LocalDate.now(clock);
        LocalDate due = resolveDueDate(hint, today);
        return due.atTime(9, 0).atZone(clock.getZone()).toInstant();
    }

    private LocalDate resolveDueDate(String hint, LocalDate today) {
        if (hint != null && !hint.isBlank()) {
            String h = normalize(hint);
            if (h.contains("today") || h.contains("eod") || h.contains("end of day")) {
                return today;
            }
            if (h.contains("tomorrow")) {
                return today.plusDays(1);
            }
            java.util.regex.Matcher weeks = java.util.regex.Pattern
                    .compile("(\\d+)\\s*week").matcher(h);
            if (weeks.find()) {
                return today.plusWeeks(Long.parseLong(weeks.group(1)));
            }
            if (h.contains("next week")) {
                return today.plusWeeks(1);
            }
            java.util.regex.Matcher days = java.util.regex.Pattern
                    .compile("(\\d+)\\s*(?:business\\s*)?day").matcher(h);
            if (days.find()) {
                return today.plusDays(Long.parseLong(days.group(1)));
            }
            for (DayOfWeek day : DayOfWeek.values()) {
                if (h.contains(day.name().toLowerCase(Locale.ROOT))) {
                    return nextWeekday(today, day);
                }
            }
        }
        return plusBusinessDays(today, DEFAULT_DUE_BUSINESS_DAYS);
    }

    private LocalDate nextWeekday(LocalDate from, DayOfWeek target) {
        LocalDate date = from.plusDays(1);
        while (date.getDayOfWeek() != target) {
            date = date.plusDays(1);
        }
        return date;
    }

    private LocalDate plusBusinessDays(LocalDate from, int businessDays) {
        LocalDate date = from;
        int added = 0;
        while (added < businessDays) {
            date = date.plusDays(1);
            if (date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return date;
    }

    private CrmTaskDraft.Priority priority(String value) {
        if (value != null) {
            try {
                return CrmTaskDraft.Priority.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // Fall through to the default below.
            }
        }
        return CrmTaskDraft.Priority.MEDIUM;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String orUnknownLabel(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }

    /** Transcript-derived values for empty CRM fields — object-type aware, easily extended. */
    private List<FieldFill> fieldFills(CrmObject object, Prospect prospect) {
        if (object.type() == CrmObjectType.CONTACT) {
            return List.of(
                    new FieldFill("jobtitle", "Job title", roleForContact(object, prospect)),
                    new FieldFill("company", "Company", prospect.getName()));
        }
        String domain = prospect.getDomains().isEmpty() ? null : prospect.getDomains().get(0);
        return List.of(new FieldFill("domain", "Domain", domain));
    }

    private String roleForContact(CrmObject contact, Prospect prospect) {
        String label = normalize(contact.label());
        for (Contact c : prospect.getContacts()) {
            if (c.name() != null && !c.name().isBlank() && label.contains(normalize(c.name()))) {
                return c.role();
            }
        }
        return null;
    }

    private Optional<CrmObject> narrowToContact(CrmProvider provider, CrmObject company, Prospect prospect, Run run) {
        Set<String> prospectNames = new LinkedHashSet<>();
        for (Contact c : prospect.getContacts()) {
            if (c.name() != null && !c.name().isBlank()) {
                prospectNames.add(normalize(c.name()));
            }
        }
        for (ProvidedContact c : run.getProvidedContacts()) {
            if (c.name() != null && !c.name().isBlank()) {
                prospectNames.add(normalize(c.name()));
            }
        }
        if (prospectNames.isEmpty()) {
            return Optional.empty();
        }
        for (CrmObject contact : provider.contactsOfCompany(company.id())) {
            String label = normalize(contact.label());
            if (prospectNames.stream().anyMatch(name -> label.contains(name) || name.contains(label))) {
                return Optional.of(contact);
            }
        }
        return Optional.empty();
    }

    private List<String> lookupEmails(Run run) {
        List<String> emails = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String email : run.getContactEmails()) {
            if (email != null && !email.isBlank() && seen.add(email.trim().toLowerCase(Locale.ROOT))) {
                emails.add(email.trim());
            }
        }
        return emails;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String orNull(String value, String fallback) {
        return value != null && !value.isBlank() ? value : fallback;
    }

    private record FieldFill(String field, String label, String value) {
    }
}
