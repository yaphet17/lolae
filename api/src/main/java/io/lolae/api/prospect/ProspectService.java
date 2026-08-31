package io.lolae.api.prospect;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.Party;
import io.lolae.api.common.jpa.JsonMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Owns the prospect memory (FR-4): resolves the durable {@link Prospect} for a call, computes deltas
 * versus the prior profile (FR-4.2), then merges — never overwrites — the new call into it (FR-4.4).
 * Objection recurrence is keyed by {@link io.lolae.api.analysis.ObjectionType} in Phase 2; Phase 3
 * upgrades matching to embedding similarity.
 */
@Service
public class ProspectService {

    private final ProspectRepository prospects;
    private final ObjectionRepository objections;
    private final CommitmentRepository commitments;

    public ProspectService(ProspectRepository prospects, ObjectionRepository objections,
                           CommitmentRepository commitments) {
        this.prospects = prospects;
        this.objections = objections;
        this.commitments = commitments;
    }

    /**
     * Applies one analyzed call to the prospect's memory and returns the resolved prospect id plus the
     * deltas. Requires a prospect name on the analysis (Meet attendee resolution is Phase 6); a blank
     * name fails so the orchestrator records the Memory step skipped rather than guessing (US-3).
     */
    /** Loads a prospect by id for downstream agents (A4/A5) that need its slug, stage, and contacts. */
    @Transactional(readOnly = true)
    public Optional<Prospect> find(UUID id) {
        return prospects.findById(id);
    }

    /** A prospect by id within an account — the account-scoped detail lookup (empty across accounts). */
    @Transactional(readOnly = true)
    public Optional<Prospect> find(UUID id, UUID accountId) {
        return prospects.findByIdAndAccountId(id, accountId);
    }

    /**
     * Resolves the account's prospect that owns any of the given attendee email domains (FR-1.7). Returns
     * empty when none match — the Meet run is then held in pending-mapping rather than guessed (US-3).
     * Scoped to {@code accountId} so a call from one customer never resolves onto another's prospect.
     */
    @Transactional(readOnly = true)
    public Optional<Prospect> resolveByDomain(UUID accountId, Collection<String> domains) {
        for (String domain : normalizedDomains(domains)) {
            Optional<Prospect> match = prospects.findByAccountIdAndDomain(accountId, domain);
            if (match.isPresent()) {
                return match;
            }
        }
        return Optional.empty();
    }

    /**
     * Records email domains against a prospect so future calls from the same domain resolve automatically
     * (US-2). Called when a pending-mapping is resolved; existing domains are kept (merge, never replace).
     */
    @Transactional
    public void addDomains(UUID prospectId, Collection<String> domains) {
        Prospect prospect = prospects.findById(prospectId).orElseThrow(
                () -> new IllegalStateException("Prospect not found: " + prospectId));
        List<String> merged = new ArrayList<>(prospect.getDomains());
        Set<String> known = new LinkedHashSet<>(merged);
        for (String domain : normalizedDomains(domains)) {
            if (known.add(domain)) {
                merged.add(domain);
            }
        }
        prospect.setDomains(merged);
        prospects.save(prospect);
    }

    /**
     * Creates an account-scoped prospect for a resolved pending-mapping, seeding the attendee domains that
     * will match it. Scoped to the account, so future calls from that domain resolve within the same
     * account only; {@code createdByUserId} stamps who resolved it for the UI.
     */
    @Transactional
    public Prospect createForMapping(UUID accountId, UUID createdByUserId, String name, Collection<String> domains) {
        return prospects.save(new Prospect()
                .setAccountId(accountId)
                .setCreatedByUserId(createdByUserId)
                .setName(name.trim())
                .setSlug(uniqueSlug(accountId, name))
                .setDomains(new ArrayList<>(normalizedDomains(domains))));
    }

    private Set<String> normalizedDomains(Collection<String> domains) {
        Set<String> set = new LinkedHashSet<>();
        if (domains != null) {
            for (String domain : domains) {
                if (domain != null && !domain.isBlank()) {
                    set.add(domain.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return set;
    }

    private String uniqueSlug(UUID accountId, String name) {
        String base = slugify(name);
        String slug = base;
        int suffix = 2;
        while (slugTaken(accountId, slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    private boolean slugTaken(UUID accountId, String slug) {
        return (accountId == null
                ? prospects.findByAccountIdIsNullAndSlug(slug)
                : prospects.findByAccountIdAndSlug(accountId, slug)).isPresent();
    }

    /** Prospect list / autocomplete (FR-7): the account's prospects by name, or those matching {@code q}. */
    @Transactional(readOnly = true)
    public List<Prospect> list(UUID accountId, String q) {
        return q == null || q.isBlank()
                ? prospects.findByAccountIdOrderByNameAsc(accountId)
                : prospects.findByAccountIdAndNameContainingIgnoreCaseOrderByNameAsc(accountId, q.trim());
    }

    /** All objections for a prospect (any status) — the prospect-detail objection list. */
    @Transactional(readOnly = true)
    public List<Objection> objectionsFor(UUID prospectId) {
        return objections.findByProspectId(prospectId);
    }

    /** All commitments for a prospect (any status) — the commitments-ledger view (US-4/US-7). */
    @Transactional(readOnly = true)
    public List<Commitment> commitmentsFor(UUID prospectId) {
        return commitments.findByProspectId(prospectId);
    }

    /**
     * Merges the Researcher's grounded findings into the profile (FR-3.2): stores the highlights and
     * unions the source URLs onto {@code research_sources}, never overwriting prior research. Only
     * sourced research is written (the Researcher returns not-identified when it has no sources).
     */
    @Transactional
    public void attachResearch(UUID prospectId, String highlights, List<String> sources) {
        Prospect prospect = prospects.findById(prospectId).orElseThrow(
                () -> new IllegalStateException("Prospect not found for research: " + prospectId));

        JsonMap firmographics = prospect.getFirmographics() == null ? new JsonMap() : prospect.getFirmographics();
        if (highlights != null && !highlights.isBlank()) {
            firmographics.put("researchHighlights", highlights);
        }
        prospect.setFirmographics(firmographics);

        Set<String> known = new LinkedHashSet<>(prospect.getResearchSources());
        List<String> merged = new ArrayList<>(prospect.getResearchSources());
        for (String source : sources) {
            if (source != null && !source.isBlank() && known.add(source)) {
                merged.add(source);
            }
        }
        prospect.setResearchSources(merged);
        prospects.save(prospect);
    }

    /** Prospects worth a prep brief (FR-6.2): those with an open commitment or an unresolved objection. */
    @Transactional(readOnly = true)
    public List<Prospect> prepCandidates() {
        Set<UUID> ids = new LinkedHashSet<>(objections.findDistinctProspectIdsByStatus(ObjectionStatus.OPEN));
        ids.addAll(commitments.findDistinctProspectIdsByStatus(CommitmentStatus.OPEN));
        return prospects.findAllById(ids);
    }

    /** Prep candidates within one account (the on-demand tick, scoped to the caller's account). */
    @Transactional(readOnly = true)
    public List<Prospect> prepCandidates(UUID accountId) {
        return prepCandidates().stream()
                .filter(p -> accountId != null && accountId.equals(p.getAccountId()))
                .toList();
    }

    /** Unresolved objections for a prospect — the prep brief's "still open" list. */
    @Transactional(readOnly = true)
    public List<Objection> openObjections(UUID prospectId) {
        return objections.findByProspectIdAndStatus(prospectId, ObjectionStatus.OPEN);
    }

    /** Open commitments for a prospect — the commitments-ledger view surfaced in prep briefs (US-4). */
    @Transactional(readOnly = true)
    public List<Commitment> openCommitments(UUID prospectId) {
        return commitments.findByProspectId(prospectId).stream()
                .filter(c -> c.getStatus() == CommitmentStatus.OPEN)
                .toList();
    }

    /** Display names for a set of prospect ids, in the given order, skipping any that no longer exist. */
    @Transactional(readOnly = true)
    public List<String> namesOf(List<UUID> ids) {
        List<String> names = new ArrayList<>();
        for (UUID id : ids) {
            prospects.findById(id).ifPresent(p -> names.add(p.getName()));
        }
        return names;
    }

    /**
     * Applies one analyzed call to the prospect's memory. When {@code boundProspectId} is set the call is
     * merged into that already-resolved prospect (a Meet call matched by domain, or a resolved
     * pending-mapping, FR-1.7) rather than resolving one from the analysis name — the domain resolution is
     * trusted over what the transcript happens to say. Otherwise the prospect is resolved by name within
     * {@code accountId} (so one account never merges onto another's prospect), creating one stamped with
     * {@code createdByUserId} on a miss; a blank name fails so the orchestrator records the Memory step
     * skipped rather than guessing (US-3).
     */
    @Transactional
    public MemoryResult applyCall(CallAnalysis analysis, UUID runId, Instant occurredAt, UUID boundProspectId,
                                  UUID accountId, UUID createdByUserId) {
        Prospect prospect;
        boolean firstRun;
        if (boundProspectId != null) {
            prospect = prospects.findById(boundProspectId).orElseThrow(
                    () -> new IllegalStateException("Bound prospect not found: " + boundProspectId));
            firstRun = prospect.getStage() == null;
        } else {
            String name = analysis.prospectName();
            if (name == null || name.isBlank()) {
                throw new IllegalStateException("Analysis has no prospect name — cannot resolve a prospect");
            }
            String slug = slugify(name);
            Optional<Prospect> existing = accountId == null
                    ? prospects.findByAccountIdIsNullAndSlug(slug)
                    : prospects.findByAccountIdAndSlug(accountId, slug);
            firstRun = existing.isEmpty();
            prospect = existing.orElseGet(() -> prospects.save(new Prospect()
                    .setAccountId(accountId)
                    .setCreatedByUserId(createdByUserId)
                    .setName(name)
                    .setSlug(slug)));
        }

        List<Objection> priorOpen = firstRun
                ? List.of()
                : objections.findByProspectIdAndStatus(prospect.getId(), ObjectionStatus.OPEN);
        List<Commitment> priorCommitments = firstRun
                ? List.of()
                : commitments.findByProspectId(prospect.getId());

        Deltas deltas = computeDeltas(analysis, prospect, priorOpen, priorCommitments, firstRun);
        merge(analysis, prospect, priorOpen, priorCommitments, runId);
        prospects.save(prospect);

        return new MemoryResult(prospect.getId(), deltas);
    }

    private Deltas computeDeltas(CallAnalysis analysis, Prospect prospect, List<Objection> priorOpen,
                                 List<Commitment> priorCommitments, boolean firstRun) {
        Set<String> priorTopics = normalizedSet(prospect.getTopics());
        List<String> newTopics = new ArrayList<>();
        List<String> recurringTopics = new ArrayList<>();
        for (String topic : analysis.topics()) {
            (priorTopics.contains(normalize(topic)) ? recurringTopics : newTopics).add(topic);
        }

        Set<CallAnalysis.Objection> raisedNow = new LinkedHashSet<>(analysis.objections());
        Set<io.lolae.api.analysis.ObjectionType> typesRaisedNow = new LinkedHashSet<>();
        analysis.objections().forEach(o -> typesRaisedNow.add(o.type()));

        List<String> objectionsRaised = new ArrayList<>();
        for (CallAnalysis.Objection o : raisedNow) {
            boolean recurring = priorOpen.stream().anyMatch(p -> p.getType() == o.type());
            if (!recurring) {
                objectionsRaised.add(o.type() + ": " + o.description());
            }
        }
        List<String> objectionsResolved = new ArrayList<>();
        for (Objection p : priorOpen) {
            if (!typesRaisedNow.contains(p.getType())) {
                objectionsResolved.add(p.getType() + " not raised — likely resolved: \"" + p.getQuote() + "\"");
            }
        }

        Set<String> priorCommitmentTexts = new LinkedHashSet<>();
        priorCommitments.forEach(c -> priorCommitmentTexts.add(normalize(c.getText())));
        List<String> commitmentsNew = new ArrayList<>();
        for (CallAnalysis.Commitment c : analysis.commitments()) {
            if (!priorCommitmentTexts.contains(normalize(c.text()))) {
                commitmentsNew.add(c.party() + ": " + c.text());
            }
        }
        List<String> commitmentsCarried = priorCommitments.stream()
                .filter(c -> c.getStatus() == CommitmentStatus.OPEN)
                .map(c -> c.getMadeBy() + ": " + c.getText())
                .toList();

        String stageFrom = prospect.getStage();
        String stageTo = stageOf(analysis.callType());
        return new Deltas(firstRun, newTopics, recurringTopics, objectionsRaised, objectionsResolved,
                commitmentsNew, commitmentsCarried, stageFrom, stageTo);
    }

    private void merge(CallAnalysis analysis, Prospect prospect, List<Objection> priorOpen,
                       List<Commitment> priorCommitments, UUID runId) {
        mergeContacts(analysis, prospect);
        mergeTopics(analysis, prospect);
        mergeFeatureInterests(analysis, prospect, runId);
        mergeObjections(analysis, prospect, priorOpen, runId);
        mergeCommitments(analysis, prospect, priorCommitments);

        prospect.setStage(stageOf(analysis.callType()));
        if (analysis.dealHealth() != null) {
            prospect.setDealHealth(analysis.dealHealth().name());
        }
    }

    private void mergeContacts(CallAnalysis analysis, Prospect prospect) {
        List<Contact> contacts = new ArrayList<>(prospect.getContacts());
        Set<String> known = new LinkedHashSet<>();
        contacts.forEach(c -> known.add(normalize(c.name())));
        for (CallAnalysis.Participant p : analysis.participants()) {
            if (p.side() == Party.PROSPECT && p.name() != null && known.add(normalize(p.name()))) {
                contacts.add(new Contact(p.name(), p.role()));
            }
        }
        prospect.setContacts(contacts);
    }

    private void mergeTopics(CallAnalysis analysis, Prospect prospect) {
        List<String> topics = new ArrayList<>(prospect.getTopics());
        Set<String> known = normalizedSet(topics);
        for (String topic : analysis.topics()) {
            if (known.add(normalize(topic))) {
                topics.add(topic);
            }
        }
        prospect.setTopics(topics);
    }

    private void mergeFeatureInterests(CallAnalysis analysis, Prospect prospect, UUID runId) {
        List<FeatureInterest> interests = new ArrayList<>(prospect.getFeatureInterests());
        Set<String> known = new LinkedHashSet<>();
        interests.forEach(f -> known.add(normalize(f.label())));
        for (CallAnalysis.FeatureRequest fr : analysis.featureRequests()) {
            if (fr.request() != null && known.add(normalize(fr.request()))) {
                interests.add(new FeatureInterest(fr.request(), fr.quote(), runId));
            }
        }
        prospect.setFeatureInterests(interests);
    }

    private void mergeObjections(CallAnalysis analysis, Prospect prospect, List<Objection> priorOpen, UUID runId) {
        Set<io.lolae.api.analysis.ObjectionType> typesRaisedNow = new LinkedHashSet<>();
        analysis.objections().forEach(o -> typesRaisedNow.add(o.type()));

        for (CallAnalysis.Objection o : analysis.objections()) {
            boolean recurring = priorOpen.stream().anyMatch(p -> p.getType() == o.type());
            if (!recurring) {
                objections.save(new Objection()
                        .setProspectId(prospect.getId())
                        .setType(o.type())
                        .setQuote(o.quote() != null ? o.quote() : o.description())
                        .setStatus(ObjectionStatus.OPEN)
                        .setRaisedInRun(runId));
            }
        }
        for (Objection p : priorOpen) {
            if (!typesRaisedNow.contains(p.getType())) {
                objections.save(p.setStatus(ObjectionStatus.RESOLVED).setResolvedInRun(runId));
            }
        }
    }

    private void mergeCommitments(CallAnalysis analysis, Prospect prospect, List<Commitment> priorCommitments) {
        Set<String> known = new LinkedHashSet<>();
        priorCommitments.forEach(c -> known.add(normalize(c.getText())));
        for (CallAnalysis.Commitment c : analysis.commitments()) {
            if (c.text() != null && known.add(normalize(c.text()))) {
                commitments.save(new Commitment()
                        .setProspectId(prospect.getId())
                        .setMadeBy(c.party() != null ? c.party() : Party.US)
                        .setText(c.text())
                        .setDueHint(c.dueHint())
                        .setStatus(CommitmentStatus.OPEN));
            }
        }
    }

    private Set<String> normalizedSet(List<String> values) {
        Set<String> set = new LinkedHashSet<>();
        values.forEach(v -> set.add(normalize(v)));
        return set;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String stageOf(CallType callType) {
        return callType == null ? null : callType.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private String slugify(String name) {
        String slug = name.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        return slug.isEmpty() ? "prospect" : slug;
    }
}
