package io.lolae.api.mapping;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.run.Run;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A Meet run awaiting prospect resolution (FR-1.7). The attendee domains/emails come from the run's
 * pending context and drive the one-click resolve; no transcript content is exposed (NFR-5).
 */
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
