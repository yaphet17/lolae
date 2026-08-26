package io.lolae.api.run;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Client view of a run and its ledger (US-7). No transcript content is exposed (NFR-5). */
public record RunResponse(
        UUID id,
        RunStatus status,
        RunSource source,
        UUID prospectId,
        Instant occurredAt,
        Instant createdAt,
        Instant updatedAt,
        List<ActionResponse> actions
) {

    public static RunResponse from(Run run) {
        List<ActionResponse> actions = run.getActions().stream()
                .map(ActionResponse::from)
                .toList();
        return new RunResponse(
                run.getId(),
                run.getStatus(),
                run.getSource(),
                run.getProspectId(),
                run.getOccurredAt(),
                run.getCreatedAt(),
                run.getUpdatedAt(),
                actions);
    }

    public record ActionResponse(
            PipelineAgent agent,
            ActionType type,
            ActionStatus status,
            String ref,
            boolean simulated,
            Instant at
    ) {
        public static ActionResponse from(Action action) {
            return new ActionResponse(
                    action.getAgent(),
                    action.getType(),
                    action.getStatus(),
                    action.getRef(),
                    action.isSimulated(),
                    action.getAt());
        }
    }
}
