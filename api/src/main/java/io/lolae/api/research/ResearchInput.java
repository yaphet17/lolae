package io.lolae.api.research;

import java.util.List;

public record ResearchInput(String companyName, List<String> topics) {

    public ResearchInput {
        topics = topics == null ? List.of() : List.copyOf(topics);
    }
}
