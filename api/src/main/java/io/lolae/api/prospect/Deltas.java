package io.lolae.api.prospect;

import java.util.List;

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
