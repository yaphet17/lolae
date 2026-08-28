package io.lolae.api.research;

import java.util.List;

/**
 * What the Researcher (A2) found about the prospect company. {@code identified} is false when the
 * company could not be confidently identified, in which case research is skipped (FR-3.3) and nothing
 * is written to the profile. When identified, {@code highlights} is grounded free text and
 * {@code sources} are the URLs it was grounded in (FR-3.2) — no ungrounded claim ever enters
 * ({@code sources} is never empty on an identified result).
 */
public record ResearchResult(boolean identified, String highlights, List<String> sources) {

    public ResearchResult {
        sources = sources == null ? List.of() : List.copyOf(sources);
    }

    /** The result for a company that could not be identified — research skipped, profile untouched. */
    public static ResearchResult notIdentified() {
        return new ResearchResult(false, null, List.of());
    }
}
