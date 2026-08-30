package io.lolae.api.integration.jira;

import io.lolae.api.backlog.LogTicketTracker;
import io.lolae.api.backlog.TicketTracker;
import io.lolae.api.common.config.DryRunProperties;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Multi-tenant Jira routing: a run with no tenant (or a tenant that has not connected Jira) resolves to
 * the log adapter, and a tenant with a connection resolves to a live Jira adapter that is cached until the
 * connection changes.
 */
class TenantTicketTrackersTest {

    private final JiraConnectionService connections = Mockito.mock(JiraConnectionService.class);
    private final LogTicketTracker fallback = new LogTicketTracker(new DryRunProperties(true));
    private final TenantTicketTrackers trackers = new TenantTicketTrackers(connections, fallback);

    @Test
    void nullTenantResolvesToLogAdapter() {
        assertThat(trackers.forTenant(null)).isSameAs(fallback);
    }

    @Test
    void unconnectedTenantResolvesToLogAdapter() {
        when(connections.find("tenant-a")).thenReturn(Optional.empty());
        assertThat(trackers.forTenant("tenant-a")).isSameAs(fallback);
    }

    @Test
    void connectedTenantResolvesToJiraAdapterAndCachesIt() {
        JiraConnection connection = new JiraConnection().setOwnerId("tenant-a")
                .setBaseUrl("https://acme.atlassian.net").setEmail("rep@acme.com").setApiToken("enc")
                .setProjectKey("ACME").setDefaultIssueType("Task");
        when(connections.find("tenant-a")).thenReturn(Optional.of(connection));
        when(connections.toConfig(connection)).thenReturn(new JiraConfig(
                "https://acme.atlassian.net", "rep@acme.com", "plain", "ACME", "Task"));

        TicketTracker first = trackers.forTenant("tenant-a");
        TicketTracker second = trackers.forTenant("tenant-a");

        assertThat(first).isInstanceOf(JiraTicketTracker.class);
        assertThat(second).isSameAs(first); // built once, then cached
        Mockito.verify(connections, Mockito.times(1)).toConfig(connection);
    }
}
