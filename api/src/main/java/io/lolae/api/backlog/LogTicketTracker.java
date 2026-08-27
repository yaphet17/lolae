package io.lolae.api.backlog;

import io.lolae.api.common.config.DryRunProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Default {@code TicketTracker}: records the intended action instead of calling Jira (DC-3, FR-5.3).
 * It knows no candidates, so the Backlog agent's dedup runs entirely off the local embedding index.
 * Reports {@link #simulated()} from the DRY_RUN flag so runs against it are marked simulated.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.tickets", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogTicketTracker implements TicketTracker {

    private static final Logger log = LoggerFactory.getLogger(LogTicketTracker.class);

    private final DryRunProperties dryRun;

    public LogTicketTracker(DryRunProperties dryRun) {
        this.dryRun = dryRun;
    }

    @Override
    public List<Ticket> search(TicketQuery query) {
        return List.of();
    }

    @Override
    public TicketRef create(TicketRequest request) {
        String key = "LOG-" + UUID.randomUUID().toString().substring(0, 8);
        log.info("Ticket create (log provider) key={} title={} labels={}", key, request.title(), request.labels());
        return new TicketRef(key, "log://tickets/" + key);
    }

    @Override
    public void comment(String ticketKey, String comment) {
        log.info("Ticket comment (log provider) key={} chars={}", ticketKey, comment.length());
    }

    @Override
    public void addLabels(String ticketKey, List<String> labels) {
        log.info("Ticket labels (log provider) key={} labels={}", ticketKey, labels);
    }

    @Override
    public boolean simulated() {
        return dryRun.dryRun();
    }
}
