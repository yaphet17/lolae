package io.lolae.api.integration.jira;

import io.lolae.api.backlog.LogTicketTracker;
import io.lolae.api.backlog.TicketTracker;
import io.lolae.api.common.config.DryRunProperties;
import io.lolae.api.integration.connection.Connection;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Multi-tenant Jira routing (user-scoped): a run with no owner (or an owner that has not connected Jira)
 * resolves to the simulated log adapter, and an owner with a connection resolves to a live Jira adapter that
 * is cached until the connection changes.
 */
class TenantTicketTrackersTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();

    private final JiraConnectionService connections = Mockito.mock(JiraConnectionService.class);
    // Dry-run off, so a false simulated() would surface if the fallback were the raw log adapter.
    private final TenantTicketTrackers trackers =
            new TenantTicketTrackers(connections, new LogTicketTracker(new DryRunProperties(false)));

    @Test
    void nullOwnerResolvesToSimulatedFallback() {
        TicketTracker resolved = trackers.forOwner(null, null);
        assertThat(resolved).isNotInstanceOf(JiraTicketTracker.class);
        assertThat(resolved.simulated()).isTrue(); // no real Jira write — ledger stays truthful
    }

    @Test
    void unconnectedOwnerResolvesToSimulatedFallback() {
        when(connections.find(ACCOUNT, USER)).thenReturn(Optional.empty());
        TicketTracker resolved = trackers.forOwner(ACCOUNT, USER);
        assertThat(resolved).isNotInstanceOf(JiraTicketTracker.class);
        assertThat(resolved.simulated()).isTrue();
    }

    @Test
    void connectedOwnerResolvesToJiraAdapterAndCachesIt() {
        Connection connection = new Connection();
        when(connections.find(ACCOUNT, USER)).thenReturn(Optional.of(connection));
        when(connections.toConfig(connection)).thenReturn(new JiraConfig(
                "https://acme.atlassian.net", "rep@acme.com", "plain", "ACME", "Task"));

        TicketTracker first = trackers.forOwner(ACCOUNT, USER);
        TicketTracker second = trackers.forOwner(ACCOUNT, USER);

        assertThat(first).isInstanceOf(JiraTicketTracker.class);
        assertThat(second).isSameAs(first); // built once, then cached
        Mockito.verify(connections, Mockito.times(1)).toConfig(connection);
    }
}
