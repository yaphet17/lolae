package io.lolae.api.briefing;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.backlog.BacklogResult;
import io.lolae.api.crm.CrmContext;
import io.lolae.api.prospect.domain.Deltas;
import io.lolae.api.prospect.domain.Prospect;

import java.util.List;
import java.util.UUID;

public record BriefingInput(UUID accountId, Prospect prospect, CallAnalysis analysis, Deltas deltas,
                            BacklogResult backlog, String researchHighlights, List<String> skippedSteps,
                            CrmContext crm) {

    public BriefingInput {
        skippedSteps = skippedSteps == null ? List.of() : List.copyOf(skippedSteps);
    }
}
