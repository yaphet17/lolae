package io.lolae.api.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Fixture {@code LanguageModel} for tests and local runs — no network. It cannot fabricate a typed
 * result for an arbitrary schema, so {@link #generate} is unsupported until a phase supplies canned
 * fixtures; embeddings return a deterministic zero vector and grounding returns empty text.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.ai", name = "provider", havingValue = "canned", matchIfMissing = true)
public class CannedLanguageModel implements LanguageModel {

    private static final Logger log = LoggerFactory.getLogger(CannedLanguageModel.class);
    private static final int EMBEDDING_DIMENSIONS = 768;

    @Override
    public <T> T generate(String model, String prompt, Class<T> type) {
        throw new UnsupportedOperationException(
                "CannedLanguageModel has no fixture for " + type.getSimpleName() + " (model=" + model + ")");
    }

    @Override
    public Grounded generateGrounded(String model, String prompt) {
        log.info("Canned grounded generation model={} promptChars={}", model, prompt.length());
        return new Grounded("", List.of());
    }

    @Override
    public float[] embed(String text) {
        return new float[EMBEDDING_DIMENSIONS];
    }
}
