package io.lolae.api.research;

import io.lolae.api.ai.Agent;
import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.LanguageModel;
import io.lolae.api.ai.LanguageModel.Grounded;
import org.springframework.stereotype.Component;

@Component
public class Researcher extends Agent<ResearchInput, ResearchResult> {

    private static final String UNKNOWN = "UNKNOWN";

    private final LanguageModel languageModel;
    private final AiProperties ai;

    public Researcher(LanguageModel languageModel, AiProperties ai) {
        this.languageModel = languageModel;
        this.ai = ai;
    }

    @Override
    public String name() {
        return "researcher";
    }

    @Override
    protected ResearchResult run(ResearchInput input) {
        if (input.companyName() == null || input.companyName().isBlank()) {
            return ResearchResult.notIdentified();
        }
        Grounded grounded = languageModel.generateGrounded(ai.modelFor("researcher"), prompt(input));
        String text = grounded.text() == null ? "" : grounded.text().trim();
        // An answer with no grounding sources is an unsourced claim and must not enter the profile.
        if (text.isBlank() || text.equalsIgnoreCase(UNKNOWN) || grounded.sources().isEmpty()) {
            return ResearchResult.notIdentified();
        }
        return new ResearchResult(true, text, grounded.sources());
    }

    private String prompt(ResearchInput input) {
        String topics = input.topics().isEmpty() ? "—" : String.join(", ", input.topics());
        return """
                You are a sales researcher. Using web search, research the company "%s" and report only
                what you can source from the search results: industry, approximate size, recent
                funding/news, notable competitors, and any hints about their tech stack. Keep it to a few
                short bullet-style lines a salesperson can skim before a call. Focus where it overlaps
                these call topics: %s.

                If you cannot confidently identify this specific company from the search results, reply
                with exactly UNKNOWN and nothing else — never guess.
                """.formatted(input.companyName(), topics);
    }
}
