package io.lolae.api.backlog;

/**
 * Domain-owned port for the issue tracker (DC-2). The Backlog agent (A4) grooms the backlog through
 * this interface; the Jira adapter arrives in Phase 3. The {@code log} adapter is the default and is
 * what {@code DRY_RUN} binds.
 */
public interface TicketTracker {

    /** Files a new ticket and returns its reference (e.g. Jira key + URL). */
    TicketRef create(TicketRequest request);

    /** Adds a comment to an existing ticket — used when a recurring ask matches an open ticket. */
    void comment(String ticketKey, String comment);

    record TicketRequest(String title, String description, java.util.List<String> labels) {
    }

    record TicketRef(String key, String url) {
    }
}
