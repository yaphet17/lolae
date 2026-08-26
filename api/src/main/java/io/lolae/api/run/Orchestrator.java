package io.lolae.api.run;

import io.lolae.api.common.jpa.JsonMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * A0 — the deterministic pipeline (§2.3). The step order is fixed by the SRS, so orchestration is
 * plain Java, not an LLM decision. Each step is isolated in its own try/catch: one failing agent is
 * recorded SKIPPED and the run continues (skip-and-log, NFR-3). Phase 1 ships stub steps that only
 * log and record a ledger entry; real agents replace the bodies phase by phase.
 */
@Component
public class Orchestrator {

    private static final Logger log = LoggerFactory.getLogger(Orchestrator.class);

    /** The A1→A5 sequence executed for every transcript run. */
    private static final List<PipelineAgent> PIPELINE = List.of(
            PipelineAgent.ANALYST,
            PipelineAgent.RESEARCHER,
            PipelineAgent.MEMORY,
            PipelineAgent.BACKLOG,
            PipelineAgent.BRIEFING);

    private final ActionLedger ledger;

    public Orchestrator(ActionLedger ledger) {
        this.ledger = ledger;
    }

    public void execute(Run run) {
        for (PipelineAgent agent : PIPELINE) {
            try {
                runStep(run, agent);
                ledger.record(run, agent, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                        null, JsonMap.of("note", "stub step"), false);
                log.info("run={} agent={} step=succeeded", run.getId(), agent);
            } catch (Throwable t) {
                ledger.record(run, agent, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                        null, JsonMap.of("error", t.getClass().getSimpleName()), false);
                log.warn("run={} agent={} step=skipped reason={}", run.getId(), agent, t.toString());
            }
        }
    }

    /** Stub: no-op until each agent is implemented in its phase. Kept as a seam for skip-and-log. */
    private void runStep(Run run, PipelineAgent agent) {
        // No behavior yet — Phase 2+ replaces this with the agent invocation.
    }
}
