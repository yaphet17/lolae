package io.lolae.api.ingestion;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import com.google.pubsub.v1.PubsubMessage;
import io.lolae.api.common.config.PubSubProvisioner;
import io.lolae.api.integration.meet.MeetProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Consumes the Pub/Sub subscription that the Google Workspace Events API delivers Meet events to (FR-1.1).
 * On a {@code transcript.v2.fileGenerated} event it hands the transcript resource reference to
 * {@link MeetIngestionService}, which fetches and converges it onto the run pipeline. Present only when the
 * live Meet provider is selected; local/test use the {@code noop} source and never subscribe. Ack on
 * success; nack on failure for redelivery (ingestion is idempotent on the conference-record id, NFR-2).
 */
@Component
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "meet")
public class MeetEventSubscriber {

    private static final Logger log = LoggerFactory.getLogger(MeetEventSubscriber.class);
    private static final String FILE_GENERATED = "google.workspace.meet.transcript.v2.fileGenerated";

    private final PubSubTemplate pubSubTemplate;
    private final PubSubProvisioner provisioner;
    private final MeetIngestionService ingestionService;
    private final MeetProperties properties;
    private final ObjectMapper objectMapper;

    public MeetEventSubscriber(PubSubTemplate pubSubTemplate, PubSubProvisioner provisioner,
                               MeetIngestionService ingestionService, MeetProperties properties,
                               ObjectMapper objectMapper) {
        this.pubSubTemplate = pubSubTemplate;
        this.provisioner = provisioner;
        this.ingestionService = ingestionService;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void subscribe() {
        provisioner.ensure(properties.eventsTopic(), properties.eventsSubscription());
        pubSubTemplate.subscribe(properties.eventsSubscription(), this::handle);
        log.info("Subscribed to Meet events on {}", properties.eventsSubscription());
    }

    private void handle(BasicAcknowledgeablePubsubMessage message) {
        try {
            PubsubMessage pubsub = message.getPubsubMessage();
            String type = pubsub.getAttributesOrDefault("ce-type", "");
            if (!FILE_GENERATED.equals(type)) {
                log.debug("Ignoring non-transcript Meet event type={}", type);
                message.ack();
                return;
            }
            String ref = transcriptRef(pubsub);
            if (ref == null || ref.isBlank()) {
                log.warn("Meet fileGenerated event carried no transcript reference — acking");
                message.ack();
                return;
            }
            ingestionService.onTranscriptGenerated(subscriptionName(pubsub), ref);
            message.ack();
        } catch (Throwable t) {
            log.error("Failed to process Meet event — nacking for redelivery: {}", t.toString());
            message.nack();
        }
    }

    /** The Workspace Events subscription that delivered the event ({@code ce-source}) — routes to the tenant. */
    private String subscriptionName(PubsubMessage pubsub) {
        String source = pubsub.getAttributesOrDefault("ce-source", "");
        int idx = source.indexOf("subscriptions/");
        return idx >= 0 ? source.substring(idx) : source;
    }

    /** The transcript resource name: the CloudEvent {@code subject}, or the payload's transcript name. */
    private String transcriptRef(PubsubMessage pubsub) {
        String subject = pubsub.getAttributesOrDefault("ce-subject", "");
        if (!subject.isBlank()) {
            return subject.startsWith("//") ? subject.substring(subject.indexOf('/', 2) + 1) : subject;
        }
        String payload = pubsub.getData().toStringUtf8();
        if (payload.isBlank()) {
            return null;
        }
        JsonNode root = objectMapper.readTree(payload);
        JsonNode transcript = root.path("transcript");
        return transcript.path("name").asText(null);
    }
}
