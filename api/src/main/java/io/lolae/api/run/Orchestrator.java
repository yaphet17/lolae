package io.lolae.api.run;

import io.lolae.api.analysis.Analyst;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.ingestion.TranscriptStore;
import io.lolae.api.prospect.MemoryAgent;
import io.lolae.api.prospect.MemoryInput;
import io.lolae.api.prospect.MemoryResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * A0 — the deterministic pipeline (§2.3). The step order is fixed by the SRS, so orchestration is plain
 * Java, not an LLM decision. Each step is isolated in its own try/catch: one failing agent is recorded
 * SKIPPED and the run continues (skip-and-log, NFR-3). Phase 2 wires the real A1 Analyst and A3 Memory;
 * A2 Researcher, A4 Backlog, and A5 Briefing remain stub steps until their phases.
 */
@Component
public class Orchestrator {

    private static final Logger log = LoggerFactory.getLogger(Orchestrator.class);

    /** Steps not yet implemented — recorded so the ledger and run record show the full pipeline shape. */
    private static final List<PipelineAgent> STUB_STEPS = List.of(
            PipelineAgent.RESEARCHER,
            PipelineAgent.BACKLOG,
            PipelineAgent.BRIEFING);

    private final ActionLedger ledger;
    private final TranscriptStore transcriptStore;
    private final Analyst analyst;
    private final MemoryAgent memoryAgent;
    private final ObjectMapper objectMapper;

    public Orchestrator(ActionLedger ledger, TranscriptStore transcriptStore, Analyst analyst,
                        MemoryAgent memoryAgent, ObjectMapper objectMapper) {
        this.ledger = ledger;
        this.transcriptStore = transcriptStore;
        this.analyst = analyst;
        this.memoryAgent = memoryAgent;
        this.objectMapper = objectMapper;
    }

    public void execute(Run run) {
        CallAnalysis analysis = analyze(run);
        remember(run, analysis);
        for (PipelineAgent agent : STUB_STEPS) {
            ledger.record(run, agent, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                    null, JsonMap.of("note", "stub step"), false);
        }
    }

    /** A1 Analyst: transcript → structured CallAnalysis, stored on the run. */
    private CallAnalysis analyze(Run run) {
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
            return null;
        }
    }

    /** A3 Memory: merge the call into the prospect profile and record the deltas (skip if no analysis). */
    private void remember(Run run, CallAnalysis analysis) {
        if (analysis == null) {
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SKIPPED,
                    null, JsonMap.of("reason", "no analysis"), false);
            return;
        }
        try {
            MemoryResult result = memoryAgent.invoke(
                    new MemoryInput(analysis, run.getId(), run.getOccurredAtOrCreated()));
            run.setProspectId(result.prospectId());
            run.setDeltas(toJsonMap(result.deltas()));
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SUCCEEDED,
                    result.prospectId().toString(), JsonMap.of("firstRun", result.deltas().firstRun()), false);
            log.info("run={} agent=memory step=succeeded prospect={} firstRun={}",
                    run.getId(), result.prospectId(), result.deltas().firstRun());
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=memory step=skipped reason={}", run.getId(), t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private JsonMap toJsonMap(Object value) {
        return new JsonMap(objectMapper.convertValue(value, Map.class));
    }
}
