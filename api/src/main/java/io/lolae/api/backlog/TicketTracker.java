package io.lolae.api.backlog;

import java.util.List;

/** Port for the issue tracker; the Jira adapter lives in {@code integration/jira}, {@code log} is the default. */
public interface TicketTracker {

    List<Ticket> search(TicketQuery query);

    TicketRef create(TicketRequest request);

    void comment(String ticketKey, String comment);

    void addLabels(String ticketKey, List<String> labels);

    /** True when this adapter only simulates writes, so callers can record the action as simulated. */
    default boolean simulated() {
        return false;
    }

    record Ticket(String key, String summary, String description, String url) {
    }

    record TicketQuery(List<String> keywords, List<String> labels) {
    }

    /** A new issue to file; a null {@code issueType} means the tracker's configured default. */
    record TicketRequest(String title, String description, List<String> labels, String issueType) {
    }

    record TicketRef(String key, String url) {
    }
}
