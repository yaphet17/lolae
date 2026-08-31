package io.lolae.api.run;

import java.time.Instant;
import java.util.UUID;

/**
 * Compact run row for the run log list (US-7). No actions or transcript content (NFR-5). {@code ownerUserId}
 * / {@code ownerName} identify the account member whose call created the run, so the UI can show whose it is.
 */
public record RunSummary(
        UUID id,
        RunStatus status,
        RunSource source,
        UUID prospectId,
        UUID ownerUserId,
        String ownerName,
        Instant occurredAt,
        Instant createdAt
) {

    public static RunSummary from(Run run, String ownerName) {
        return new RunSummary(run.getId(), run.getStatus(), run.getSource(),
                run.getProspectId(), run.getCreatedByUserId(), ownerName,
                run.getOccurredAt(), run.getCreatedAt());
    }
}
