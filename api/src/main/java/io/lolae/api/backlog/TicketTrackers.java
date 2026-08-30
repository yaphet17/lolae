package io.lolae.api.backlog;

import java.util.UUID;

/**
 * Resolves the {@link TicketTracker} for a run's owner (multi-tenant SaaS): Jira is connected per user, so
 * the Backlog agent (A4) grooms into the run owner's tracker rather than one global instance. An owner with
 * no connection (or a local/dry-run deployment) resolves to the {@code log} adapter, so the pipeline
 * degrades to simulated actions instead of failing.
 */
public interface TicketTrackers {

    /**
     * The tracker for the member {@code userId} within {@code accountId}; the log adapter when they have not
     * connected Jira.
     */
    TicketTracker forOwner(UUID accountId, UUID userId);
}
