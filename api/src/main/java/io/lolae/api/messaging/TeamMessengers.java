package io.lolae.api.messaging;

/**
 * Resolves the {@link TeamMessenger} for a tenant (multi-tenant SaaS): each customer connects their own
 * Slack, so the Briefing (A5) and Prep (A6) agents post into the owner's workspace rather than one global
 * instance. A tenant with no connection (or a local/dry-run deployment) resolves to the {@code log}
 * adapter, so the pipeline degrades to a simulated post instead of failing.
 */
public interface TeamMessengers {

    /** The messenger for {@code tenantId}; the log adapter when the tenant has not connected Slack. */
    TeamMessenger forTenant(String tenantId);
}
