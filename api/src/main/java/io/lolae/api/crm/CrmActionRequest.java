package io.lolae.api.crm;

import io.lolae.api.analysis.DealHealth;
import io.lolae.api.crm.CrmProvider.StageOption;
import io.lolae.api.prospect.domain.Deltas;

import java.util.List;

/**
 * Input to the CRM action agent. {@code allowedTargets} are the lifecycle stages the record may advance to
 * (already filtered to those ahead of its current stage — the agent never demotes); {@code candidateTasks}
 * are the rep-owned follow-ups from the call the agent may turn into tasks.
 */
public record CrmActionRequest(String currentStageLabel, List<StageOption> allowedTargets,
                               DealHealth dealHealth, Deltas deltas, List<Candidate> candidateTasks) {

    /** A rep-owned action item that may become a task. */
    public record Candidate(String description, String dueHint) {
    }
}
