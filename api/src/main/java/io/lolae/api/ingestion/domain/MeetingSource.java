package io.lolae.api.ingestion.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface MeetingSource {

    Optional<FetchedTranscript> fetch(String subscriptionName, String eventRef);

    record FetchedTranscript(UUID accountId, UUID createdByUserId, String conferenceId, String content,
                             Set<String> attendeeDomains, List<String> attendeeEmails, Instant occurredAt) {
    }
}
