package io.lolae.api.crm;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.crm.CrmProvider.CrmObject;
import io.lolae.api.crm.CrmProvider.CrmObjectType;
import io.lolae.api.crm.domain.CrmChange;
import io.lolae.api.crm.domain.CrmChangeKind;
import io.lolae.api.crm.domain.CrmProposal;
import io.lolae.api.crm.domain.CrmProposalRepository;
import io.lolae.api.crm.domain.CrmProposalStatus;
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

    private final CrmProviders providers;
    private final CrmProposalRepository proposals;
    private final CrmSummaryAgent summaryAgent;
    private final CrmProperties properties;

    public CrmSyncService(CrmProviders providers, CrmProposalRepository proposals,
                          CrmSummaryAgent summaryAgent, CrmProperties properties) {
        this.providers = providers;
        this.proposals = proposals;
        this.summaryAgent = summaryAgent;
        this.properties = properties;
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

        List<CrmChange> changes = changes(target, analysis, deltas, prospect);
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
        for (CrmChange change : proposal.getChanges()) {
            if (selected.contains(change.key())) {
                writes.put(change.field(), change.proposedValue());
            }
        }
        if (writes.isEmpty()) {
            throw new BadRequestException("No changes selected to apply");
        }

        provider.updateObject(proposal.getObjectType(), proposal.getExternalObjectId(), writes);
        log.info("crm proposal={} applied fields={} object={}", proposalId, writes.keySet(),
                proposal.getExternalObjectId());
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

    private List<CrmChange> changes(CrmTarget target, CallAnalysis analysis, Deltas deltas, Prospect prospect) {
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
        return changes;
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
        // Attendee names supplied with a manual upload narrow the company to the right contact, the same way
        // the transcript-derived contacts do — an upload need not rely on the Analyst naming the person.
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
