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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    // The transcript's own resource name, wherever it sits in the event (subject is the subscription
    // target — the user — not the transcript, so we match the transcript resource pattern directly).
    private static final Pattern TRANSCRIPT_REF =
            Pattern.compile("conferenceRecords/[^/\"\\s]+/transcripts/[^/\"\\s]+");

    private final PubSubTemplate pubSubTemplate;
    private final PubSubProvisioner provisioner;
    private final MeetIngestionService ingestionService;
    private final MeetProperties properties;

    public MeetEventSubscriber(PubSubTemplate pubSubTemplate, PubSubProvisioner provisioner,
                               MeetIngestionService ingestionService, MeetProperties properties) {
        this.pubSubTemplate = pubSubTemplate;
        this.provisioner = provisioner;
        this.ingestionService = ingestionService;
        this.properties = properties;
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
            // Temporary diagnostic during live bring-up: the event envelope (resource names only, no
            // transcript content — this is a bare notification, NFR-5 safe).
            log.info("Meet event type={} subject={} data={}", type,
                    pubsub.getAttributesOrDefault("ce-subject", ""), pubsub.getData().toStringUtf8());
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

    /**
     * The transcript resource name ({@code conferenceRecords/{c}/transcripts/{t}}), matched wherever it
     * appears in the event — the data payload for a user-targeted subscription (the CloudEvent subject is
     * the target user, not the transcript). Returns null if no transcript resource is present.
     */
    private String transcriptRef(PubsubMessage pubsub) {
        String corpus = pubsub.getData().toStringUtf8() + " "
                + pubsub.getAttributesOrDefault("ce-subject", "");
        Matcher matcher = TRANSCRIPT_REF.matcher(corpus);
        return matcher.find() ? matcher.group() : null;
    }
}
