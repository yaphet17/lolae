package io.lolae.api.ingestion.service;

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

@Component
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "meet")
public class MeetEventSubscriber {

    private static final Logger log = LoggerFactory.getLogger(MeetEventSubscriber.class);
    private static final String FILE_GENERATED = "google.workspace.meet.transcript.v2.fileGenerated";
    // The transcript resource can sit anywhere in the event (the CloudEvent subject is the subscription's
    // target user, not the transcript), so match the resource pattern directly.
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

    private String subscriptionName(PubsubMessage pubsub) {
        String source = pubsub.getAttributesOrDefault("ce-source", "");
        int idx = source.indexOf("subscriptions/");
        return idx >= 0 ? source.substring(idx) : source;
    }

    private String transcriptRef(PubsubMessage pubsub) {
        String corpus = pubsub.getData().toStringUtf8() + " "
                + pubsub.getAttributesOrDefault("ce-subject", "");
        Matcher matcher = TRANSCRIPT_REF.matcher(corpus);
        return matcher.find() ? matcher.group() : null;
    }
}
