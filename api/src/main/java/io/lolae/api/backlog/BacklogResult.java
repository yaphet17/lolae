package io.lolae.api.backlog;

import java.util.List;

/**
 * What the Backlog agent (A4) did with each feature request: created a new ticket, commented on an
 * existing one (recurring ask), or skipped it (already actioned in this run). The orchestrator records
 * each outcome in the ledger and the Briefing agent (A5) links the tickets in the Slack post.
 */
public record BacklogResult(List<TicketOutcome> outcomes) {

    public BacklogResult {
        outcomes = outcomes == null ? List.of() : List.copyOf(outcomes);
    }

    public enum Action {
        CREATED,
        COMMENTED,
        SKIPPED
    }

    public record TicketOutcome(String feature, Action action, String key, String url) {
    }
}
