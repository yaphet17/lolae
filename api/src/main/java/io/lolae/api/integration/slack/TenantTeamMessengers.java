package io.lolae.api.integration.slack;

import io.lolae.api.messaging.LogTeamMessenger;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessengers;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Multi-tenant {@link TeamMessengers}: resolves the owner's connected Slack, or the {@code log} adapter
 * when the tenant has not connected one (so the pipeline degrades to a simulated post, never fails). Active
 * when {@code lolae.messenger.provider=slack}. Built adapters are cached per tenant and rebuilt when the
 * connection changes (its {@code updatedAt} fingerprint), so a reconnect takes effect without a restart.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "slack")
public class TenantTeamMessengers implements TeamMessengers {

    private final SlackConnectionService connections;
    private final TeamMessenger fallback;
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    public TenantTeamMessengers(SlackConnectionService connections, LogTeamMessenger fallback) {
        this.connections = connections;
        this.fallback = fallback;
    }

    @Override
    public TeamMessenger forTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return fallback;
        }
        Optional<SlackConnection> connection = connections.find(tenantId);
        if (connection.isEmpty()) {
            cache.remove(tenantId);
            return fallback;
        }
        Instant fingerprint = connection.get().getUpdatedAt();
        Cached cached = cache.get(tenantId);
        if (cached != null && Objects.equals(cached.fingerprint(), fingerprint)) {
            return cached.messenger();
        }
        TeamMessenger messenger = new SlackTeamMessenger(connections.toConfig(connection.get()));
        cache.put(tenantId, new Cached(fingerprint, messenger));
        return messenger;
    }

    private record Cached(Instant fingerprint, TeamMessenger messenger) {
    }
}
