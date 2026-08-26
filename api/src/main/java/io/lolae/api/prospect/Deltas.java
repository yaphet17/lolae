package io.lolae.api.prospect;

import java.util.List;

/**
 * What changed on this prospect versus their prior state (FR-4.2): new vs. recurring topics, objections
 * raised/resolved, commitments new vs. carried over, and stage progression. Stored on the run and
 * surfaced in the Slack briefing (Phase 3). {@code firstRun} means there was no prior profile.
 */
public record Deltas(
        boolean firstRun,
        List<String> newTopics,
        List<String> recurringTopics,
        List<String> objectionsRaised,
        List<String> objectionsResolved,
        List<String> commitmentsNew,
        List<String> commitmentsCarried,
        String stageFrom,
        String stageTo
) {
}
