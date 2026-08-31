package io.lolae.api.mapping.web;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.run.domain.Run;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PendingMappingResponse(
        UUID runId,
        String conferenceId,
        Instant occurredAt,
        Instant createdAt,
        List<String> attendeeDomains,
        List<String> attendeeEmails
) {

    public static PendingMappingResponse from(Run run) {
        JsonMap context = run.getPendingContext() == null ? new JsonMap() : run.getPendingContext();
        return new PendingMappingResponse(
                run.getId(),
                run.getMeetConferenceId(),
                run.getOccurredAt(),
                run.getCreatedAt(),
                context.stringList("attendeeDomains"),
                context.stringList("attendeeEmails"));
    }
}
