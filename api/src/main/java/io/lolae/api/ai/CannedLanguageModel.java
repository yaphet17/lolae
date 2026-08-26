package io.lolae.api.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Fixture {@link LanguageModel} for tests and local runs — no network, no ADC. Tests prime
 * {@link #enqueue} with the responses each {@code generate} call should return, in pipeline order;
 * {@link #generate} returns them FIFO. With nothing enqueued it throws, so an un-primed agent is
 * recorded skipped rather than silently fabricating output. Embeddings return a deterministic zero
 * vector and grounding returns empty text.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.ai", name = "provider", havingValue = "canned", matchIfMissing = true)
public class CannedLanguageModel implements LanguageModel {

    private static final Logger log = LoggerFactory.getLogger(CannedLanguageModel.class);
    private static final int EMBEDDING_DIMENSIONS = 768;

    private final Deque<Object> responses = new ArrayDeque<>();

    /** Primes the next {@code generate} response (test/local fixture). Returns {@code this} for chaining. */
    public CannedLanguageModel enqueue(Object response) {
        responses.addLast(response);
        return this;
    }

    /** Clears any primed responses — call between tests that share this singleton. */
    public void reset() {
        responses.clear();
    }

    @Override
    public <T> T generate(String model, String prompt, Class<T> type) {
        Object response = responses.pollFirst();
        if (response == null) {
            throw new UnsupportedOperationException(
                    "CannedLanguageModel has no fixture for " + type.getSimpleName() + " (model=" + model + ")");
        }
        return type.cast(response);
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
