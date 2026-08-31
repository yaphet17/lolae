package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;

import java.time.Duration;
import java.time.Instant;

public interface WorkspaceEventsClient {

    Subscription create(String accessToken, String targetResource, String topic, Duration ttl, Instant now);

    Instant renew(String accessToken, String subscriptionName, Duration ttl, Instant now);

    void delete(String accessToken, String subscriptionName);

    record Subscription(String name, Instant expireTime) {
    }

    /** Workspace Events allows one subscription per user; carries the existing name so it can be replaced. */
    class SubscriptionAlreadyExistsException extends LolaeException {

        private final String subscriptionName;

        public SubscriptionAlreadyExistsException(String subscriptionName) {
            super("Meet subscription already exists: " + subscriptionName);
            this.subscriptionName = subscriptionName;
        }

        public String subscriptionName() {
            return subscriptionName;
        }
    }
}
