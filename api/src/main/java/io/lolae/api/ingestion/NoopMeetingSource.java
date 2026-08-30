package io.lolae.api.ingestion;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Default {@code MeetingSource}: resolves nothing until the Google Meet adapter lands (Phase 6). */
@Component
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "noop", matchIfMissing = true)
public class NoopMeetingSource implements MeetingSource {

    @Override
    public Optional<FetchedTranscript> fetch(String subscriptionName, String eventRef) {
        return Optional.empty();
    }
}
