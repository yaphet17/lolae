package io.lolae.api.integration.slack;

import io.lolae.api.integration.connection.Connection;
import io.lolae.api.messaging.LogTeamMessenger;
import io.lolae.api.messaging.SimulatedTeamMessenger;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessengers;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "slack")
public class TenantTeamMessengers implements TeamMessengers {

    private static final int MAX_CACHED = 1024;

    private final SlackConnectionService connections;
    private final TeamMessenger fallback;
    private final ConcurrentHashMap<UUID, Cached> cache = new ConcurrentHashMap<>();

    public TenantTeamMessengers(SlackConnectionService connections, LogTeamMessenger log) {
        this.connections = connections;
        // No connection ⇒ nothing is really posted; mark the action simulated so the ledger is truthful.
        this.fallback = new SimulatedTeamMessenger(log);
    }

    @Override
    public TeamMessenger forAccount(UUID accountId) {
        if (accountId == null) {
            return fallback;
        }
        Optional<Connection> connection = connections.find(accountId);
        if (connection.isEmpty()) {
            cache.remove(accountId);
            return fallback;
        }
        Instant fingerprint = connection.get().getUpdatedAt();
        Cached cached = cache.get(accountId);
        if (cached != null && Objects.equals(cached.fingerprint(), fingerprint)) {
            return cached.messenger();
        }
        TeamMessenger messenger = new SlackTeamMessenger(connections.toConfig(connection.get()));
        if (cache.size() >= MAX_CACHED) {
            cache.clear();
        }
        cache.put(accountId, new Cached(fingerprint, messenger));
        return messenger;
    }

    private record Cached(Instant fingerprint, TeamMessenger messenger) {
    }
}
