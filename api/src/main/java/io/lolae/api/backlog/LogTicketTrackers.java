package io.lolae.api.backlog;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Default {@link TicketTrackers}: every owner resolves to the {@code log} adapter (DC-3, FR-5.3). Active
 * unless a live tracker provider is selected ({@code lolae.tickets.provider=jira}); keeps local/dry-run
 * runs and tests off the network.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.tickets", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogTicketTrackers implements TicketTrackers {

    private final TicketTracker log;

    public LogTicketTrackers(LogTicketTracker log) {
        this.log = log;
    }

    @Override
    public TicketTracker forOwner(UUID accountId, UUID userId) {
        return log;
    }
}
