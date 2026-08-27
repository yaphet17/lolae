package io.lolae.api.backlog;

import java.util.List;

/**
 * Domain-owned port for the issue tracker (DC-2). The Backlog agent (A4) grooms the backlog through
 * this interface; the Jira adapter lives in {@code integration/jira}. The {@code log} adapter is the
 * default and is what {@code DRY_RUN} binds. {@link #simulated()} lets a caller record the resulting
 * action as simulated without branching on a flag (DC-3, FR-5.3).
 */
public interface TicketTracker {

    /** Candidate search before a create (FR-5.1): the Jira adapter runs project-scoped JQL; log returns none. */
    List<Ticket> search(TicketQuery query);

    /** Files a new ticket and returns its reference (Jira key + URL). */
    TicketRef create(TicketRequest request);

    /** Adds a comment to an existing ticket — used when a recurring ask matches an open ticket. */
    void comment(String ticketKey, String comment);

    /** Adds labels to an existing ticket (e.g. the prospect slug when a recurring ask matches). */
    void addLabels(String ticketKey, List<String> labels);

    /** True when this adapter only simulates writes (the DRY_RUN log adapter); a real adapter returns false. */
    default boolean simulated() {
        return false;
    }

    /** A candidate issue returned by {@link #search}. */
    record Ticket(String key, String summary, String description, String url) {
    }

    /** Free-text keywords plus labels to scope a candidate search; the adapter turns these into JQL. */
    record TicketQuery(List<String> keywords, List<String> labels) {
    }

    /** A new issue to file: summary, structured (markdown) description, labels, and issue type. */
    record TicketRequest(String title, String description, List<String> labels, String issueType) {
    }

    record TicketRef(String key, String url) {
    }
}
