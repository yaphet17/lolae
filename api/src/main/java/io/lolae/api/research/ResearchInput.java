package io.lolae.api.research;

import java.util.List;

/**
 * Input to the Researcher (A2): the prospect company name to research and the topics surfaced on the
 * call, used to focus the grounded query. A blank company name yields a not-identified result (FR-3.3).
 */
public record ResearchInput(String companyName, List<String> topics) {

    public ResearchInput {
        topics = topics == null ? List.of() : List.copyOf(topics);
    }
}
