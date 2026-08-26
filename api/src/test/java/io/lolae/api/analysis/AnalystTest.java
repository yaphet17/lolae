package io.lolae.api.analysis;

import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.LanguageModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test: the Analyst delegates to the {@link LanguageModel} port using its configured model and
 * returns the structured analysis. No Spring context, no network.
 */
class AnalystTest {

    @Test
    void analyze_usesConfiguredModel_andReturnsStructuredAnalysis() {
        CallAnalysis fixture = new CallAnalysis("Acme", CallType.DISCOVERY, List.of(), List.of("pricing"),
                List.of(), List.of(), List.of(), List.of(), List.of(), DealHealth.PROMISING, "summary");
        CapturingLanguageModel model = new CapturingLanguageModel(fixture);
        AiProperties ai = new AiProperties("canned", "gemini-3.5-flash",
                Map.of("analyst", new AiProperties.Agent("gemini-3.5-pro", null)));

        CallAnalysis result = new Analyst(model, ai).invoke("Rep: hello. Prospect: what's the price?");

        assertThat(result).isSameAs(fixture);
        assertThat(model.model).isEqualTo("gemini-3.5-pro");
        assertThat(model.prompt).contains("Rep: hello");
    }

    private static final class CapturingLanguageModel implements LanguageModel {
        private final CallAnalysis response;
        private String model;
        private String prompt;

        private CapturingLanguageModel(CallAnalysis response) {
            this.response = response;
        }

        @Override
        public <T> T generate(String model, String prompt, Class<T> type) {
            this.model = model;
            this.prompt = prompt;
            return type.cast(response);
        }

        @Override
        public Grounded generateGrounded(String model, String prompt) {
            return new Grounded("", List.of());
        }

        @Override
        public float[] embed(String text) {
            return new float[0];
        }
    }
}
