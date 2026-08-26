package io.lolae.api.run;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import io.lolae.api.common.config.PubSubProvisioner;
import io.lolae.api.ingestion.IngestionProperties;
import io.lolae.api.ingestion.TranscriptEventPublisher.TranscriptReceived;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

/**
 * Consumes {@code transcripts.received} and executes the pipeline for the referenced run. Ack only on
 * success; a failure nacks for redelivery, and {@link RunService#execute} is idempotent so redelivery
 * of an already-completed run is a no-op (NFR-2).
 */
@Component
public class RunSubscriber {

    private static final Logger log = LoggerFactory.getLogger(RunSubscriber.class);

    private final PubSubTemplate pubSubTemplate;
    private final PubSubProvisioner provisioner;
    private final RunService runService;
    private final ObjectMapper objectMapper;
    private final RunProperties runProperties;
    private final IngestionProperties ingestionProperties;

    public RunSubscriber(PubSubTemplate pubSubTemplate, PubSubProvisioner provisioner, RunService runService,
                         ObjectMapper objectMapper, RunProperties runProperties,
                         IngestionProperties ingestionProperties) {
        this.pubSubTemplate = pubSubTemplate;
        this.provisioner = provisioner;
        this.runService = runService;
        this.objectMapper = objectMapper;
        this.runProperties = runProperties;
        this.ingestionProperties = ingestionProperties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void subscribe() {
        provisioner.ensure(ingestionProperties.topic(), runProperties.subscription());
        pubSubTemplate.subscribe(runProperties.subscription(), this::handle);
        log.info("Subscribed to {}", runProperties.subscription());
    }

    private void handle(BasicAcknowledgeablePubsubMessage message) {
        String payload = message.getPubsubMessage().getData().toStringUtf8();
        try {
            TranscriptReceived event = objectMapper.readValue(payload, TranscriptReceived.class);
            runService.execute(UUID.fromString(event.runId()));
            message.ack();
        } catch (Throwable t) {
            log.error("Failed to process transcript event — nacking for redelivery: {}", t.toString());
            message.nack();
        }
    }
}
