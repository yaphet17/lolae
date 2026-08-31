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
            // The deep-link to the real Jira issue / Slack message is recorded on the ledger detail so
            // the UI links straight to it (US-7) rather than constructing vendor URLs client-side.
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
