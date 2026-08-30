package io.lolae.api.backlog;

/**
 * Resolves the {@link TicketTracker} for a tenant (multi-tenant SaaS): each customer connects their own
 * Jira, so the Backlog agent (A4) grooms into the run owner's tracker rather than one global instance.
 * A tenant with no connection (or a local/dry-run deployment) resolves to the {@code log} adapter, so the
 * pipeline degrades to simulated actions instead of failing.
 */
public interface TicketTrackers {

    /** The tracker for {@code tenantId}; the log adapter when the tenant has not connected Jira. */
    TicketTracker forTenant(String tenantId);
}
