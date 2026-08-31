package io.lolae.api.prep.service;

import io.lolae.api.prep.PrepProperties;
import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import io.lolae.api.common.config.PubSubProvisioner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class PrepSubscriber {

    private static final Logger log = LoggerFactory.getLogger(PrepSubscriber.class);

    private final PubSubTemplate pubSubTemplate;
    private final PubSubProvisioner provisioner;
    private final PrepService prepService;
    private final PrepProperties properties;

    public PrepSubscriber(PubSubTemplate pubSubTemplate, PubSubProvisioner provisioner,
                          PrepService prepService, PrepProperties properties) {
        this.pubSubTemplate = pubSubTemplate;
        this.provisioner = provisioner;
        this.prepService = prepService;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void subscribe() {
        provisioner.ensure(properties.topic(), properties.subscription());
        pubSubTemplate.subscribe(properties.subscription(), this::handle);
        log.info("Subscribed to {}", properties.subscription());
    }

    private void handle(BasicAcknowledgeablePubsubMessage message) {
        try {
            prepService.runTick();
            message.ack();
        } catch (Throwable t) {
            log.error("Prep tick failed — nacking for redelivery: {}", t.toString());
            message.nack();
        }
    }
}
