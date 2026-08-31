package io.lolae.api.run.web;

import io.lolae.api.run.domain.Run;
import io.lolae.api.run.domain.RunSource;
import io.lolae.api.run.domain.RunStatus;

import java.time.Instant;
import java.util.UUID;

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
