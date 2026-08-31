package io.lolae.api.integration.jira;

import io.lolae.api.backlog.LogTicketTracker;
import io.lolae.api.backlog.SimulatedTicketTracker;
import io.lolae.api.backlog.TicketTracker;
import io.lolae.api.backlog.TicketTrackers;
import io.lolae.api.integration.connection.AdapterCache;
import io.lolae.api.integration.connection.Connection;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "lolae.tickets", name = "provider", havingValue = "jira")
public class TenantTicketTrackers implements TicketTrackers {

    private final JiraConnectionService connections;
    private final TicketTracker fallback;
    private final AdapterCache<String, TicketTracker> cache = new AdapterCache<>(1024);

    public TenantTicketTrackers(JiraConnectionService connections, LogTicketTracker log) {
        this.connections = connections;
        // No connection ⇒ nothing is really filed; mark the action simulated so the ledger is truthful.
        this.fallback = new SimulatedTicketTracker(log);
    }

    @Override
    public TicketTracker forOwner(UUID accountId, UUID userId) {
        if (accountId == null || userId == null) {
            return fallback;
        }
        String key = accountId + ":" + userId;
        Optional<Connection> connection = connections.find(accountId, userId);
        if (connection.isEmpty()) {
            cache.evict(key);
            return fallback;
        }
        return cache.resolve(key, connection.get(), c -> new JiraTicketTracker(connections.toConfig(c)));
    }
}
