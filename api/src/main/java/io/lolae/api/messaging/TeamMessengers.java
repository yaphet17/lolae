package io.lolae.api.messaging;

import java.util.UUID;

/**
 * Resolves the {@link TeamMessenger} for an account (multi-tenant SaaS): Slack is connected per account and
 * shared by its members, so the Briefing (A5) and Prep (A6) agents post into the account's workspace rather
 * than one global instance. An account with no connection (or a local/dry-run deployment) resolves to the
 * {@code log} adapter, so the pipeline degrades to a simulated post instead of failing.
 */
public interface TeamMessengers {

    /** The messenger for {@code accountId}; the log adapter when the account has not connected Slack. */
    TeamMessenger forAccount(UUID accountId);
}
