package io.lolae.api.ingestion.service;

import io.lolae.api.ingestion.domain.MeetingSource;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "noop", matchIfMissing = true)
public class NoopMeetingSource implements MeetingSource {

    @Override
    public Optional<FetchedTranscript> fetch(String subscriptionName, String eventRef) {
        return Optional.empty();
    }
}
