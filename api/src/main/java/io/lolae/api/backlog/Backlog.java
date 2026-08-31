package io.lolae.api.backlog;

import io.lolae.api.ai.Agent;
import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.LanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.backlog.BacklogResult.Action;
import io.lolae.api.backlog.BacklogResult.TicketOutcome;
import io.lolae.api.backlog.TicketTracker.Ticket;
import io.lolae.api.backlog.TicketTracker.TicketQuery;
import io.lolae.api.backlog.TicketTracker.TicketRef;
import io.lolae.api.backlog.TicketTracker.TicketRequest;
import io.lolae.api.prospect.Contact;
import io.lolae.api.prospect.Prospect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A4 — the Backlog agent. Turns the call's feature requests into groomed Jira tickets without duplicates
 * (FR-5.1): for each request it shortlists existing tickets by embedding cosine distance over the local
 * index (pgvector) plus a project-scoped JQL search, asks the model for a conservative pairwise
 * judgment, then <b>comments + labels</b> on a match or <b>creates</b> on a miss (cross-linking a near
 * miss). Control flow is deterministic Java; the model is used only for the same/different judgment.
 * The orchestrator wraps {@link #invoke} in skip-and-log (NFR-3) and records each outcome in the ledger.
 */
@Component
public class Backlog extends Agent<BacklogInput, BacklogResult> {

    private static final Logger log = LoggerFactory.getLogger(Backlog.class);

    /** Only tickets at least this close (cosine distance) are considered as dedup candidates. */
    private static final double SHORTLIST_DISTANCE = 0.35;
    private static final int CANDIDATE_LIMIT = 5;
    private static final List<String> BASE_LABELS = List.of("lolae");

    private final LanguageModel languageModel;
    private final AiProperties ai;
    private final TicketTrackers trackers;
    private final TicketIndexStore index;

    public Backlog(LanguageModel languageModel, AiProperties ai, TicketTrackers trackers, TicketIndexStore index) {
        this.languageModel = languageModel;
        this.ai = ai;
        this.trackers = trackers;
        this.index = index;
    }

    @Override
    public String name() {
        return "backlog";
    }

    @Override
    protected BacklogResult run(BacklogInput input) {
        // Multi-tenant: file into the run owner's connected Jira (or the log adapter when unconnected).
        TicketTracker tickets = trackers.forOwner(input.accountId(), input.userId());
        List<TicketOutcome> outcomes = new ArrayList<>();
        for (CallAnalysis.FeatureRequest request : input.analysis().featureRequests()) {
            if (request.request() == null || request.request().isBlank()) {
                continue;
            }
            if (input.alreadyActioned().contains(normalize(request.request()))) {
                outcomes.add(new TicketOutcome(request.request(), Action.SKIPPED, null, null));
                continue;
            }
            outcomes.add(groom(request, input, tickets));
        }
        return new BacklogResult(outcomes);
    }

    private TicketOutcome groom(CallAnalysis.FeatureRequest request, BacklogInput input, TicketTracker tickets) {
        float[] vector = languageModel.embed(canonicalText(request));
        Candidate best = bestCandidate(request, vector, tickets);

        if (best != null && judgeSame(request, best)) {
            String slug = input.prospect().getSlug();
            tickets.comment(best.key(), recurrenceComment(request, input));
            tickets.addLabels(best.key(), List.of(slug));
            log.info("agent=backlog feature=\"{}\" match={} action=commented", request.request(), best.key());
            return new TicketOutcome(request.request(), Action.COMMENTED, best.key(), best.url());
        }

        TicketRef ref = tickets.create(buildRequest(request, input));
        index.insert(ref.key(), ref.url(), request.request(), input.prospect().getSlug(), vector);
        if (best != null) {
            // Near miss the model judged distinct: create but cross-link so the relationship is visible.
            tickets.comment(ref.key(), "Possibly related to " + best.key() + " (" + best.featureLabel() + ").");
        }
        log.info("agent=backlog feature=\"{}\" action=created key={}", request.request(), ref.key());
        return new TicketOutcome(request.request(), Action.CREATED, ref.key(), ref.url());
    }

    /** Closest candidate under the shortlist threshold, drawn from the local index and a JQL search. */
    private Candidate bestCandidate(CallAnalysis.FeatureRequest request, float[] vector, TicketTracker tickets) {
        List<Candidate> candidates = new ArrayList<>();
        for (TicketIndexStore.Candidate c : index.nearest(vector, CANDIDATE_LIMIT, SHORTLIST_DISTANCE)) {
            candidates.add(new Candidate(c.jiraKey(), c.url(), c.featureLabel(), c.distance()));
        }
        // The JQL search only widens dedup candidates; a search outage must not block ticket creation.
        try {
            for (Ticket t : tickets.search(new TicketQuery(keywords(request), BASE_LABELS))) {
                double distance = cosineDistance(vector, languageModel.embed(t.summary() + " " + t.description()));
                if (distance <= SHORTLIST_DISTANCE) {
                    candidates.add(new Candidate(t.key(), t.url(), t.summary(), distance));
                }
            }
        } catch (Throwable t) {
            log.warn("agent=backlog jql-search failed, using local index only: {}", t.toString());
        }
        return candidates.stream().min((a, b) -> Double.compare(a.distance(), b.distance())).orElse(null);
    }

    private boolean judgeSame(CallAnalysis.FeatureRequest request, Candidate candidate) {
        DedupVerdict verdict = languageModel.generate(ai.modelFor("backlog"),
                pairwisePrompt(request, candidate), DedupVerdict.class);
        return verdict != null && verdict.sameRequest();
    }

    private TicketRequest buildRequest(CallAnalysis.FeatureRequest request, BacklogInput input) {
        Prospect prospect = input.prospect();
        List<String> labels = new ArrayList<>(BASE_LABELS);
        labels.add(prospect.getSlug());
        // Null issue type means "the tracker's configured default" — the agent stays vendor-agnostic.
        return new TicketRequest(request.request(), description(request, input), labels, null);
    }

    private String description(CallAnalysis.FeatureRequest request, BacklogInput input) {
        Prospect prospect = input.prospect();
        String contacts = prospect.getContacts().stream().map(Contact::name)
                .filter(n -> n != null && !n.isBlank()).reduce((a, b) -> a + ", " + b).orElse("—");
        return """
                *Problem:* %s
                > %s
                *Prospect:* %s — stage %s, deal health %s
                *Contacts:* %s
                *Business impact:* %s""".formatted(
                orDash(request.interpretation()),
                orDash(request.quote()),
                prospect.getName(),
                orDash(prospect.getStage()),
                orDash(prospect.getDealHealth()),
                contacts,
                orDash(input.analysis().summary()));
    }

    private String recurrenceComment(CallAnalysis.FeatureRequest request, BacklogInput input) {
        LocalDate date = LocalDate.ofInstant(input.occurredAt(), ZoneOffset.UTC);
        return "Also requested by %s on %s: '%s'".formatted(
                input.prospect().getName(), date, orDash(request.quote()));
    }

    private String pairwisePrompt(CallAnalysis.FeatureRequest request, Candidate candidate) {
        return """
                You are grooming a product backlog. Decide whether these two describe the SAME underlying
                feature request. Be conservative: only answer sameRequest=true when they are clearly the
                same ask, not merely the same topic area.

                New request: %s
                Interpretation: %s

                Existing ticket: %s

                Return sameRequest (boolean) and a one-line reasoning.
                """.formatted(orDash(request.request()), orDash(request.interpretation()),
                orDash(candidate.featureLabel()));
    }

    private String canonicalText(CallAnalysis.FeatureRequest request) {
        return (orDash(request.request()) + " " + orDash(request.interpretation())).trim();
    }

    private List<String> keywords(CallAnalysis.FeatureRequest request) {
        List<String> words = new ArrayList<>();
        for (String token : (request.request() == null ? "" : request.request()).split("[^\\p{Alnum}]+")) {
            if (token.length() > 2) {
                words.add(token);
            }
        }
        return words;
    }

    private double cosineDistance(float[] a, float[] b) {
        if (a.length != b.length) {
            return 2.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 2.0;
        }
        return 1.0 - dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private record Candidate(String key, String url, String featureLabel, double distance) {
    }
}
