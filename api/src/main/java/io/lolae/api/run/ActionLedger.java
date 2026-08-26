package io.lolae.api.run;

import io.lolae.api.common.jpa.JsonMap;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Writes ledger entries and is the single place later phases consult before performing a side effect
 * (NFR-2). Phase 1 uses it to record each pipeline step; the {@code simulated} flag carries DRY_RUN.
 */
@Component
public class ActionLedger {

    private final ActionRepository actions;
    private final Clock clock;

    public ActionLedger(ActionRepository actions, Clock clock) {
        this.actions = actions;
        this.clock = clock;
    }

    public Action record(Run run, PipelineAgent agent, ActionType type, ActionStatus status,
                         String ref, JsonMap detail, boolean simulated) {
        Action action = new Action()
                .setRun(run)
                .setAgent(agent)
                .setType(type)
                .setStatus(status)
                .setRef(ref)
                .setDetail(detail)
                .setSimulated(simulated)
                .setAt(Instant.now(clock));
        return actions.save(action);
    }
}
