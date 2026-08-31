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
        JsonMap context = run.getPendingContext();
        return new PendingMappingResponse(
                run.getId(),
                run.getMeetConferenceId(),
                run.getOccurredAt(),
                run.getCreatedAt(),
                stringList(context, "attendeeDomains"),
                stringList(context, "attendeeEmails"));
    }

    @SuppressWarnings("unchecked")
    private static List<String> stringList(JsonMap context, String key) {
        if (context == null || !(context.get(key) instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(String::valueOf).toList();
    }
}
