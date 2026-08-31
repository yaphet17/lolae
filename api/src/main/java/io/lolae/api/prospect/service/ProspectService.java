package io.lolae.api.prospect.service;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.Party;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.prospect.domain.Commitment;
import io.lolae.api.prospect.domain.CommitmentRepository;
import io.lolae.api.prospect.domain.CommitmentStatus;
import io.lolae.api.prospect.domain.Contact;
import io.lolae.api.prospect.domain.Deltas;
import io.lolae.api.prospect.domain.FeatureInterest;
import io.lolae.api.prospect.domain.MemoryResult;
import io.lolae.api.prospect.domain.Objection;
import io.lolae.api.prospect.domain.ObjectionRepository;
import io.lolae.api.prospect.domain.ObjectionStatus;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.domain.ProspectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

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

    @Transactional(readOnly = true)
    public Optional<Prospect> find(UUID id) {
        return prospects.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Prospect> find(UUID id, UUID accountId) {
        return prospects.findByIdAndAccountId(id, accountId);
    }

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

    @Transactional(readOnly = true)
    public List<Prospect> list(UUID accountId, String q) {
        return q == null || q.isBlank()
                ? prospects.findByAccountIdOrderByNameAsc(accountId)
                : prospects.findByAccountIdAndNameContainingIgnoreCaseOrderByNameAsc(accountId, q.trim());
    }

    @Transactional(readOnly = true)
    public List<Objection> objectionsFor(UUID prospectId) {
        return objections.findByProspectId(prospectId);
    }

    @Transactional(readOnly = true)
    public List<Commitment> commitmentsFor(UUID prospectId) {
        return commitments.findByProspectId(prospectId);
    }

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

    @Transactional(readOnly = true)
    public List<Prospect> prepCandidates() {
        Set<UUID> ids = new LinkedHashSet<>(objections.findDistinctProspectIdsByStatus(ObjectionStatus.OPEN));
        ids.addAll(commitments.findDistinctProspectIdsByStatus(CommitmentStatus.OPEN));
        return prospects.findAllById(ids);
    }

    @Transactional(readOnly = true)
    public List<Prospect> prepCandidates(UUID accountId) {
        if (accountId == null) {
            return List.of();
        }
        Set<UUID> ids = new LinkedHashSet<>(
                objections.findDistinctProspectIdsByAccountAndStatus(accountId, ObjectionStatus.OPEN));
        ids.addAll(commitments.findDistinctProspectIdsByAccountAndStatus(accountId, CommitmentStatus.OPEN));
        return prospects.findAllById(ids);
    }

    @Transactional(readOnly = true)
    public List<Objection> openObjections(UUID prospectId) {
        return objections.findByProspectIdAndStatus(prospectId, ObjectionStatus.OPEN);
    }

    @Transactional(readOnly = true)
    public List<Commitment> openCommitments(UUID prospectId) {
        return commitments.findByProspectIdAndStatus(prospectId, CommitmentStatus.OPEN);
    }

    @Transactional(readOnly = true)
    public List<String> namesOf(List<UUID> ids) {
        Map<UUID, String> byId = new HashMap<>();
        prospects.findAllById(ids).forEach(p -> byId.put(p.getId(), p.getName()));
        return ids.stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    @Transactional
    public MemoryResult applyCall(CallAnalysis analysis, UUID runId, Instant occurredAt, UUID boundProspectId,
                                  UUID accountId, UUID createdByUserId) {
        Prospect prospect;
        boolean firstRun;
        // A pre-bound prospect (Meet domain match or resolved mapping) is trusted over the transcript name.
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
