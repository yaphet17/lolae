package io.lolae.api.ai;

import java.util.List;

/** Port for language-model access; vendor SDK types never cross this boundary. */
public interface LanguageModel {

    /** Structured generation: the model returns JSON conforming to {@code type}, deserialized to it. */
    <T> T generate(String model, String prompt, Class<T> type);

    /** Grounded generation: free text plus the source URLs the answer was grounded in. */
    Grounded generateGrounded(String model, String prompt);

    float[] embed(String text);

    record Grounded(String text, List<String> sources) {
    }
}
