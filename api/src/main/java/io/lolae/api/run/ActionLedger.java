package io.lolae.api.run;

import io.lolae.api.common.jpa.JsonMap;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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

    /** True if the run already has a successful side effect of this type — the redelivery guard (NFR-2). */
    public boolean hasSucceeded(Run run, ActionType type) {
        return actions.findByRunId(run.getId()).stream()
                .anyMatch(a -> a.getType() == type && a.getStatus() == ActionStatus.SUCCEEDED);
    }

    /**
     * Normalized feature labels already actioned (created or commented) in this run, so the Backlog agent
     * re-processing a redelivered run does not file a second ticket for the same request (NFR-2).
     */
    public Set<String> actionedFeatures(Run run) {
        Set<String> features = new LinkedHashSet<>();
        List<Action> entries = actions.findByRunId(run.getId());
        for (Action action : entries) {
            if ((action.getType() == ActionType.JIRA_CREATE || action.getType() == ActionType.JIRA_UPDATE)
                    && action.getDetail() != null) {
                Object feature = action.getDetail().get("feature");
                if (feature != null) {
                    features.add(feature.toString().trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return features;
    }
}
