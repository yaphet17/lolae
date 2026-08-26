package io.lolae.api.ingestion;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

/** Publishes a {@code transcripts.received} event carrying the run id for the subscriber to execute. */
@Component
public class TranscriptEventPublisher {

    private final PubSubTemplate pubSubTemplate;
    private final ObjectMapper objectMapper;
    private final IngestionProperties properties;

    public TranscriptEventPublisher(PubSubTemplate pubSubTemplate, ObjectMapper objectMapper,
                                    IngestionProperties properties) {
        this.pubSubTemplate = pubSubTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public void publish(UUID runId) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(new TranscriptReceived(runId.toString()));
        } catch (RuntimeException e) {
            throw new LolaeException("Failed to serialize transcript event: " + e.getMessage());
        }
        pubSubTemplate.publish(properties.topic(), payload);
    }

    public record TranscriptReceived(String runId) {
    }
}
