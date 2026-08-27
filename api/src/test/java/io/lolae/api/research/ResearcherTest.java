package io.lolae.api.research;

import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.CannedLanguageModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A2 Researcher (FR-3): grounding is mandatory, so only a grounded answer with sources enters the
 * profile (FR-3.1/3.2); an unidentifiable company (UNKNOWN, blank text, or no sources) is skipped, not
 * failed (FR-3.3). Runs on the canned grounded fixture — no Vertex/Search network.
 */
class ResearcherTest {

    private final CannedLanguageModel canned = new CannedLanguageModel();
    private final Researcher researcher = new Researcher(canned,
            new AiProperties("canned", "gemini-3.5-flash", Map.of()));

    @Test
    void groundedAnswerWithSourcesIsIdentified() {
        canned.enqueueGrounded("Acme is a Series B fintech.", "https://news.example/acme", "https://acme.example");

        ResearchResult result = researcher.invoke(new ResearchInput("Acme", List.of("SSO")));

        assertThat(result.identified()).isTrue();
        assertThat(result.highlights()).contains("Series B fintech");
        assertThat(result.sources()).containsExactly("https://news.example/acme", "https://acme.example");
    }

    @Test
    void answerWithoutSourcesIsNotIdentified() {
        // Grounding is mandatory (FR-3.1): text with no sources is an ungrounded claim and must not enter.
        canned.enqueueGrounded("Acme is probably a startup.");

        ResearchResult result = researcher.invoke(new ResearchInput("Acme", List.of()));

        assertThat(result.identified()).isFalse();
        assertThat(result.sources()).isEmpty();
    }

    @Test
    void unknownAnswerIsNotIdentified() {
        canned.enqueueGrounded("UNKNOWN", "https://example.com");

        ResearchResult result = researcher.invoke(new ResearchInput("Nonexistent Co", List.of()));

        assertThat(result.identified()).isFalse();
    }

    @Test
    void blankCompanyNameIsNotIdentified() {
        ResearchResult result = researcher.invoke(new ResearchInput("  ", List.of()));

        assertThat(result.identified()).isFalse();
    }
}
