package io.lolae.api.run;

import io.lolae.api.analysis.Analyst;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.backlog.Backlog;
import io.lolae.api.backlog.BacklogInput;
import io.lolae.api.backlog.BacklogResult;
import io.lolae.api.backlog.TicketTrackers;
import io.lolae.api.briefing.Briefing;
import io.lolae.api.briefing.BriefingInput;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.identity.User;
import io.lolae.api.identity.UserRepository;
import io.lolae.api.ingestion.TranscriptStore;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.prospect.Deltas;
import io.lolae.api.prospect.MemoryAgent;
import io.lolae.api.prospect.MemoryInput;
import io.lolae.api.prospect.MemoryResult;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectService;
import io.lolae.api.prep.SignalService;
import io.lolae.api.research.ResearchInput;
import io.lolae.api.research.ResearchResult;
import io.lolae.api.research.Researcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A0 — the deterministic pipeline (§2.3). The step order is fixed by the SRS, so orchestration is plain
 * Java, not an LLM decision. Each step is isolated in its own try/catch: one failing agent is recorded
 * SKIPPED and the run continues (skip-and-log, NFR-3). Phase 3 wires the real A4 Backlog and A5 Briefing
 * onto Phase 2's A1 Analyst and A3 Memory; A2 Researcher remains a stub until Phase 4. Every side effect
 * consults the ledger first so Pub/Sub redelivery never double-acts (NFR-2).
 */
@Component
public class Orchestrator {

    private static final Logger log = LoggerFactory.getLogger(Orchestrator.class);

    private final ActionLedger ledger;
    private final TranscriptStore transcriptStore;
    private final Analyst analyst;
    private final MemoryAgent memoryAgent;
    private final ProspectService prospectService;
    private final Researcher researcher;
    private final Backlog backlog;
    private final Briefing briefing;
    private final SignalService signalService;
    private final TicketTrackers trackers;
    private final TeamMessengers messengers;
    private final UserRepository users;
    private final ObjectMapper objectMapper;

    public Orchestrator(ActionLedger ledger, TranscriptStore transcriptStore, Analyst analyst,
                        MemoryAgent memoryAgent, ProspectService prospectService, Researcher researcher,
                        Backlog backlog, Briefing briefing, SignalService signalService,
                        TicketTrackers trackers, TeamMessengers messengers, UserRepository users,
                        ObjectMapper objectMapper) {
        this.ledger = ledger;
        this.transcriptStore = transcriptStore;
        this.analyst = analyst;
        this.memoryAgent = memoryAgent;
        this.prospectService = prospectService;
        this.researcher = researcher;
        this.backlog = backlog;
        this.briefing = briefing;
        this.signalService = signalService;
        this.trackers = trackers;
        this.messengers = messengers;
        this.users = users;
        this.objectMapper = objectMapper;
    }

    /**
     * The key identifying which tenant's connected Jira/Slack a run's side effects use. Integrations are
     * still keyed by the owner's Identity Platform uid (per-user connection tables); the generic
     * account/user-scoped connection store replaces this bridge in the next phase. Null (webhook, or an
     * unknown user) routes to the log/simulated adapters, exactly as before.
     */
    private String connectionOwnerKey(Run run) {
        return run.getCreatedByUserId() == null ? null
                : users.findById(run.getCreatedByUserId()).map(User::getAuthProviderId).orElse(null);
    }

    public void execute(Run run) {
        List<String> skipped = new ArrayList<>();
        CallAnalysis analysis = analyze(run, skipped);
        MemoryResult memory = remember(run, analysis, skipped);
        Prospect prospect = memory == null ? null
                : prospectService.find(memory.prospectId()).orElse(null);
        ResearchResult research = research(run, analysis, prospect, skipped);
        BacklogResult backlogResult = groom(run, analysis, prospect, skipped);
        recordSignals(run, prospect, backlogResult);
        brief(run, analysis, memory, prospect, backlogResult, research, skipped);
    }

    /** A1 Analyst: transcript → structured CallAnalysis, stored on the run. */
    private CallAnalysis analyze(Run run, List<String> skipped) {
        try {
            String transcript = transcriptStore.fetch(run.getTranscriptUri());
            CallAnalysis analysis = analyst.invoke(transcript);
            run.setCallAnalysis(toJsonMap(analysis));
            ledger.record(run, PipelineAgent.ANALYST, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                    null, JsonMap.of("callType", String.valueOf(analysis.callType())), false);
            log.info("run={} agent=analyst step=succeeded prospect={}", run.getId(), analysis.prospectName());
            return analysis;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.ANALYST, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=analyst step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Analyst");
            return null;
        }
    }

    /** A3 Memory: merge the call into the prospect profile and record the deltas (skip if no analysis). */
    private MemoryResult remember(Run run, CallAnalysis analysis, List<String> skipped) {
        if (analysis == null) {
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SKIPPED,
                    null, JsonMap.of("reason", "no analysis"), false);
            skipped.add("Memory");
            return null;
        }
        try {
            // A Meet run (or a resolved pending-mapping) carries the prospect resolved by attendee domain;
            // bind the call to it rather than re-deriving one from the transcript name (FR-1.7).
            MemoryResult result = memoryAgent.invoke(new MemoryInput(analysis, run.getId(),
                    run.getOccurredAtOrCreated(), run.getProspectId(),
                    run.getAccountId(), run.getCreatedByUserId()));
            run.setProspectId(result.prospectId());
            run.setDeltas(toJsonMap(result.deltas()));
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SUCCEEDED,
                    result.prospectId().toString(), JsonMap.of("firstRun", result.deltas().firstRun()), false);
            log.info("run={} agent=memory step=succeeded prospect={} firstRun={}",
                    run.getId(), result.prospectId(), result.deltas().firstRun());
            return result;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=memory step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Memory");
            return null;
        }
    }

    /**
     * A2 Researcher: grounded research on the prospect company (FR-3), merged onto the profile. A company
     * that cannot be identified is skipped, not failed (FR-3.3) — a normal SUCCEEDED step with nothing
     * written; only a thrown error counts as a skipped-and-logged failure (NFR-3).
     */
    private ResearchResult research(Run run, CallAnalysis analysis, Prospect prospect, List<String> skipped) {
        if (analysis == null || prospect == null) {
            ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("reason", analysis == null ? "no analysis" : "no prospect"), false);
            return null;
        }
        try {
            ResearchResult result = researcher.invoke(new ResearchInput(prospect.getName(), analysis.topics()));
            if (!result.identified()) {
                ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                        null, JsonMap.of("identified", false), false);
                log.info("run={} agent=researcher step=succeeded identified=false", run.getId());
                return result;
            }
            prospectService.attachResearch(prospect.getId(), result.highlights(), result.sources());
            ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                    null, JsonMap.of("identified", true).and("sources", result.sources().size()), false);
            log.info("run={} agent=researcher step=succeeded sources={}", run.getId(), result.sources().size());
            return result;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=researcher step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Researcher");
            return null;
        }
    }

    /**
     * Records each prospect's demand for the tickets A4 filed/updated this run, feeding the cross-prospect
     * signal count (FR-6.3). Best-effort: a signal-store hiccup must never fail the pipeline.
     */
    private void recordSignals(Run run, Prospect prospect, BacklogResult backlogResult) {
        if (prospect == null || backlogResult == null) {
            return;
        }
        for (BacklogResult.TicketOutcome outcome : backlogResult.outcomes()) {
            if (outcome.action() == BacklogResult.Action.SKIPPED || outcome.key() == null) {
                continue;
            }
            try {
                signalService.recordDemand(outcome.key(), outcome.url(), outcome.feature(), prospect.getId());
            } catch (Throwable t) {
                log.warn("run={} agent=backlog signal recordDemand failed key={}: {}",
                        run.getId(), outcome.key(), t.toString());
            }
        }
    }

    /** A4 Backlog: dedup-aware Jira grooming; each create/comment is a ledger side effect (FR-5.1, NFR-2). */
    private BacklogResult groom(Run run, CallAnalysis analysis, Prospect prospect, List<String> skipped) {
        if (analysis == null || prospect == null) {
            ledger.record(run, PipelineAgent.BACKLOG, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("reason", analysis == null ? "no analysis" : "no prospect"), false);
            skipped.add("Backlog");
            return null;
        }
        try {
            String owner = connectionOwnerKey(run);
            BacklogResult result = backlog.invoke(new BacklogInput(owner, analysis, prospect,
                    run.getOccurredAtOrCreated(), ledger.actionedFeatures(run)));
            boolean simulated = trackers.forTenant(owner).simulated();
            int created = 0;
            int commented = 0;
            for (BacklogResult.TicketOutcome outcome : result.outcomes()) {
                switch (outcome.action()) {
                    case CREATED -> {
                        ledger.record(run, PipelineAgent.BACKLOG, ActionType.JIRA_CREATE,
                                ActionStatus.SUCCEEDED, outcome.key(),
                                JsonMap.of("feature", outcome.feature()).and("url", outcome.url()), simulated);
                        created++;
                    }
                    case COMMENTED -> {
                        ledger.record(run, PipelineAgent.BACKLOG, ActionType.JIRA_UPDATE,
                                ActionStatus.SUCCEEDED, outcome.key(),
                                JsonMap.of("feature", outcome.feature()).and("url", outcome.url()), simulated);
                        commented++;
                    }
                    case SKIPPED -> { /* already actioned in this run — no second side effect (NFR-2) */ }
                }
            }
            // Always leave a step marker so the pipeline shape is visible even when nothing was filed.
            ledger.record(run, PipelineAgent.BACKLOG, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED, null,
                    JsonMap.of("created", created).and("commented", commented), simulated);
            log.info("run={} agent=backlog step=succeeded created={} commented={}", run.getId(), created, commented);
            return result;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.BACKLOG, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=backlog step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Backlog");
            return null;
        }
    }

    /** A5 Briefing: post one Slack briefing per run; the ledger guard makes redelivery a no-op (NFR-2). */
    private void brief(Run run, CallAnalysis analysis, MemoryResult memory, Prospect prospect,
                       BacklogResult backlogResult, ResearchResult research, List<String> skipped) {
        if (ledger.hasSucceeded(run, ActionType.SLACK_POST)) {
            log.info("run={} agent=briefing already posted — skipping redelivered briefing", run.getId());
            return;
        }
        try {
            Deltas deltas = memory == null ? null : memory.deltas();
            String researchHighlights = research != null && research.identified() ? research.highlights() : null;
            String owner = connectionOwnerKey(run);
            MessageRef ref = briefing.invoke(new BriefingInput(owner, prospect, analysis, deltas,
                    backlogResult, researchHighlights, skipped));
            ledger.record(run, PipelineAgent.BRIEFING, ActionType.SLACK_POST, ActionStatus.SUCCEEDED,
                    ref.ref(), JsonMap.of("channel", ref.channel()).and("url", ref.url()),
                    messengers.forTenant(owner).simulated());
            log.info("run={} agent=briefing step=succeeded channel={}", run.getId(), ref.channel());
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.BRIEFING, ActionType.SLACK_POST, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=briefing step=skipped reason={}", run.getId(), t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private JsonMap toJsonMap(Object value) {
        return new JsonMap(objectMapper.convertValue(value, Map.class));
    }
}
