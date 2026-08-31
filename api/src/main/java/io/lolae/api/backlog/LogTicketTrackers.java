package io.lolae.api.backlog;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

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
