package io.lolae.api.run.web;

import io.lolae.api.run.domain.Action;
import io.lolae.api.run.domain.ActionStatus;
import io.lolae.api.run.domain.ActionType;
import io.lolae.api.run.domain.PipelineAgent;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.domain.RunSource;
import io.lolae.api.run.domain.RunStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RunResponse(
        UUID id,
        RunStatus status,
        RunSource source,
        UUID prospectId,
        UUID ownerUserId,
        String ownerName,
        Instant occurredAt,
        Instant createdAt,
        Instant updatedAt,
        List<ActionResponse> actions
) {

    public static RunResponse from(Run run, String ownerName) {
        List<ActionResponse> actions = run.getActions().stream()
                .map(ActionResponse::from)
                .toList();
        return new RunResponse(
                run.getId(),
                run.getStatus(),
                run.getSource(),
                run.getProspectId(),
                run.getCreatedByUserId(),
                ownerName,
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
            String url,
            boolean simulated,
            Instant at
    ) {
        public static ActionResponse from(Action action) {
            Object url = action.getDetail() == null ? null : action.getDetail().get("url");
            return new ActionResponse(
                    action.getAgent(),
                    action.getType(),
                    action.getStatus(),
                    action.getRef(),
                    url == null ? null : url.toString(),
                    action.isSimulated(),
                    action.getAt());
        }
    }
}
