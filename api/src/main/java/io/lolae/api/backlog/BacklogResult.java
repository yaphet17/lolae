package io.lolae.api.backlog;

import java.util.List;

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
