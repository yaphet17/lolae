package io.lolae.api.briefing;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.backlog.BacklogResult;
import io.lolae.api.prospect.Deltas;
import io.lolae.api.prospect.Prospect;

import java.util.List;

/**
 * Input to the Briefing agent (A5). Every field is nullable/possibly-empty: an unanalyzable or partly
 * skipped run still gets a briefing that reports what could not be done (NFR-3). {@code skippedSteps}
 * carries the human-readable names of pipeline steps that were skipped this run.
 */
public record BriefingInput(Prospect prospect, CallAnalysis analysis, Deltas deltas,
                            BacklogResult backlog, List<String> skippedSteps) {

    public BriefingInput {
        skippedSteps = skippedSteps == null ? List.of() : List.copyOf(skippedSteps);
    }
}
