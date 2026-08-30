package io.lolae.api.integration.meet;

import java.time.Duration;
import java.time.Instant;

/**
 * Domain-owned port for the Google Workspace Events subscriptions that deliver Meet {@code fileGenerated}
 * events (DC-2, FR-1.1/1.2). Subscriptions are user-owned and time-limited, so each call carries the
 * connected user's access token, and the connection lifecycle creates, renews before expiry, and deletes
 * them. The {@code google} adapter calls the real API; a safe default rejects use until it is configured.
 */
public interface WorkspaceEventsClient {

    /** Creates a subscription for {@code targetResource} delivering to {@code topic}; returns its name + expiry. */
    Subscription create(String accessToken, String targetResource, String topic, Duration ttl, Instant now);

    /** Renews the subscription for another {@code ttl}; returns the expiry now in effect. */
    Instant renew(String accessToken, String subscriptionName, Duration ttl, Instant now);

    /** Deletes the subscription (best-effort on disconnect). */
    void delete(String accessToken, String subscriptionName);

    record Subscription(String name, Instant expireTime) {
    }
}
