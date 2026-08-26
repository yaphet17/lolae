package io.lolae.api.backlog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Default {@code TicketTracker}: records the intended action instead of calling Jira (DC-3, FR-5.3). */
@Component
@ConditionalOnProperty(prefix = "lolae.tickets", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogTicketTracker implements TicketTracker {

    private static final Logger log = LoggerFactory.getLogger(LogTicketTracker.class);

    @Override
    public TicketRef create(TicketRequest request) {
        String key = "LOG-" + UUID.randomUUID().toString().substring(0, 8);
        log.info("Ticket create (log provider) key={} title={} labels={}", key, request.title(), request.labels());
        return new TicketRef(key, "log://tickets/" + key);
    }

    @Override
    public void comment(String ticketKey, String comment) {
        log.info("Ticket comment (log provider) key={} comment={}", ticketKey, comment);
    }
}
