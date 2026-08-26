package io.lolae.api.common.config;

import com.google.cloud.spring.pubsub.PubSubAdmin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Idempotently ensures a topic and one subscription to it exist. Used for the local Pub/Sub emulator
 * where nothing pre-creates them; a no-op in production (auto-provision off, Terraform owns them).
 */
@Component
public class PubSubProvisioner {

    private static final Logger log = LoggerFactory.getLogger(PubSubProvisioner.class);

    private final ObjectProvider<PubSubAdmin> pubSubAdmin;
    private final PubSubProperties properties;

    public PubSubProvisioner(ObjectProvider<PubSubAdmin> pubSubAdmin, PubSubProperties properties) {
        this.pubSubAdmin = pubSubAdmin;
        this.properties = properties;
    }

    public void ensure(String topic, String subscription) {
        if (!properties.autoProvision()) {
            return;
        }
        PubSubAdmin admin = pubSubAdmin.getIfAvailable();
        if (admin == null) {
            log.warn("auto-provision enabled but no PubSubAdmin bean available");
            return;
        }
        try {
            if (admin.getTopic(topic) == null) {
                admin.createTopic(topic);
                log.info("Created Pub/Sub topic {}", topic);
            }
            if (admin.getSubscription(subscription) == null) {
                admin.createSubscription(subscription, topic);
                log.info("Created Pub/Sub subscription {} -> {}", subscription, topic);
            }
        } catch (Throwable t) {
            log.warn("Pub/Sub provisioning of topic={} subscription={} did not complete: {}",
                    topic, subscription, t.toString());
        }
    }
}
