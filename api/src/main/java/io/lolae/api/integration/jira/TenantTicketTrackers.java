package io.lolae.api.integration.jira;

import io.lolae.api.backlog.LogTicketTracker;
import io.lolae.api.backlog.SimulatedTicketTracker;
import io.lolae.api.backlog.TicketTracker;
import io.lolae.api.backlog.TicketTrackers;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Multi-tenant {@link TicketTrackers}: resolves the run owner's connected Jira, or a <b>simulated</b>
 * adapter when the tenant has not connected one — the pipeline degrades to a simulated action (recorded
 * {@code simulated=true} on the ledger), never a real write and never a failure. Active when
 * {@code lolae.tickets.provider=jira}. Built adapters are cached per tenant and rebuilt when the
 * connection changes (its {@code updatedAt} fingerprint), so a reconnect takes effect without a restart.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.tickets", name = "provider", havingValue = "jira")
public class TenantTicketTrackers implements TicketTrackers {

    /** Bound on distinct tenants held in the adapter cache; cleared wholesale past it (adapters rebuild). */
    private static final int MAX_CACHED = 1024;

    private final JiraConnectionService connections;
    private final TicketTracker fallback;
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    public TenantTicketTrackers(JiraConnectionService connections, LogTicketTracker log) {
        this.connections = connections;
        // No connection ⇒ nothing is really filed; mark the action simulated so the ledger is truthful.
        this.fallback = new SimulatedTicketTracker(log);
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
        if (cache.size() >= MAX_CACHED) {
            cache.clear();
        }
        cache.put(tenantId, new Cached(fingerprint, tracker));
        return tracker;
    }

    private record Cached(Instant fingerprint, TicketTracker tracker) {
    }
}
