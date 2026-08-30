package io.lolae.api.integration.jira;

import io.lolae.api.backlog.LogTicketTracker;
import io.lolae.api.backlog.TicketTracker;
import io.lolae.api.backlog.TicketTrackers;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Multi-tenant {@link TicketTrackers}: resolves the run owner's connected Jira, or the {@code log} adapter
 * when the tenant has not connected one (so the pipeline degrades to simulated actions, never fails).
 * Active when {@code lolae.tickets.provider=jira}. Built adapters are cached per tenant and rebuilt when
 * the connection changes (its {@code updatedAt} fingerprint), so a reconnect with new credentials takes
 * effect without a restart.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.tickets", name = "provider", havingValue = "jira")
public class TenantTicketTrackers implements TicketTrackers {

    private final JiraConnectionService connections;
    private final TicketTracker fallback;
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    public TenantTicketTrackers(JiraConnectionService connections, LogTicketTracker fallback) {
        this.connections = connections;
        this.fallback = fallback;
    }

    @Override
    public TicketTracker forTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return fallback;
        }
        Optional<JiraConnection> connection = connections.find(tenantId);
        if (connection.isEmpty()) {
            cache.remove(tenantId);
            return fallback;
        }
        Instant fingerprint = connection.get().getUpdatedAt();
        Cached cached = cache.get(tenantId);
        if (cached != null && Objects.equals(cached.fingerprint(), fingerprint)) {
            return cached.tracker();
        }
        TicketTracker tracker = new JiraTicketTracker(connections.toConfig(connection.get()));
        cache.put(tenantId, new Cached(fingerprint, tracker));
        return tracker;
    }

    private record Cached(Instant fingerprint, TicketTracker tracker) {
    }
}
