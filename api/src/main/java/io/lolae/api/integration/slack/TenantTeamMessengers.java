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

/**
 * Multi-tenant {@link TeamMessengers}: resolves the account's connected Slack (account-scoped, shared by
 * members), or a <b>simulated</b> adapter when the account has not connected one — the pipeline degrades to
 * a simulated post (recorded {@code simulated=true} on the ledger), never a real post and never a failure.
 * Active when {@code lolae.messenger.provider=slack}. Built adapters are cached per account and rebuilt when
 * the connection changes (its {@code updatedAt} fingerprint), so a reconnect takes effect without a restart.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "slack")
public class TenantTeamMessengers implements TeamMessengers {

    /** Bound on distinct accounts held in the adapter cache; cleared wholesale past it (adapters rebuild). */
    private static final int MAX_CACHED = 1024;

    private final SlackConnectionService connections;
    private final TeamMessenger fallback;
    private final ConcurrentHashMap<UUID, Cached> cache = new ConcurrentHashMap<>();

    public TenantTeamMessengers(SlackConnectionService connections, LogTeamMessenger log) {
        this.connections = connections;
        // No connection ⇒ nothing is really posted; mark it simulated so the ledger is truthful.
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
