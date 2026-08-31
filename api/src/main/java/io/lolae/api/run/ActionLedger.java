package io.lolae.api.run;

import io.lolae.api.common.jpa.JsonMap;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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

    public boolean hasSucceeded(Run run, ActionType type) {
        return actions.findByRunId(run.getId()).stream()
                .anyMatch(a -> a.getType() == type && a.getStatus() == ActionStatus.SUCCEEDED);
    }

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
