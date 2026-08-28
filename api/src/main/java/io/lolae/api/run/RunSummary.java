package io.lolae.api.run;

import java.time.Instant;
import java.util.UUID;

/** Compact run row for the run log list (US-7). No actions or transcript content (NFR-5). */
public record RunSummary(
        UUID id,
        RunStatus status,
        RunSource source,
        UUID prospectId,
        Instant occurredAt,
        Instant createdAt
) {

    public static RunSummary from(Run run) {
        return new RunSummary(run.getId(), run.getStatus(), run.getSource(),
                run.getProspectId(), run.getOccurredAt(), run.getCreatedAt());
    }
}
