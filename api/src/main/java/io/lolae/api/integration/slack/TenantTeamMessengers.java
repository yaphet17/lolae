package io.lolae.api.integration.slack;

import io.lolae.api.integration.connection.AdapterCache;
import io.lolae.api.integration.connection.Connection;
import io.lolae.api.messaging.LogTeamMessenger;
import io.lolae.api.messaging.SimulatedTeamMessenger;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessengers;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "slack")
public class TenantTeamMessengers implements TeamMessengers {

    private final SlackConnectionService connections;
    private final TeamMessenger fallback;
    private final AdapterCache<UUID, TeamMessenger> cache = new AdapterCache<>(1024);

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
            cache.evict(accountId);
            return fallback;
        }
        return cache.resolve(accountId, connection.get(),
                c -> new SlackTeamMessenger(connections.toConfig(c)));
    }
}
