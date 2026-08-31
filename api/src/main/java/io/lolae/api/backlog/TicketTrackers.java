package io.lolae.api.backlog;

import java.util.UUID;

/** Resolves the run owner's {@link TicketTracker} (Jira is per user); the log adapter when unconnected. */
public interface TicketTrackers {

    TicketTracker forOwner(UUID accountId, UUID userId);
}
