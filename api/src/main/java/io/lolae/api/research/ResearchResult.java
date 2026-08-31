package io.lolae.api.research;

import java.util.List;

public record ResearchResult(boolean identified, String highlights, List<String> sources) {

    public ResearchResult {
        sources = sources == null ? List.of() : List.copyOf(sources);
    }

    public static ResearchResult notIdentified() {
        return new ResearchResult(false, null, List.of());
    }
}
