package io.lolae.api.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * Fixture {@link LanguageModel} for tests and local runs — no network, no ADC. Tests prime
 * {@link #enqueue} with the responses each {@code generate} call should return, in pipeline order;
 * {@link #generate} returns them FIFO. With nothing enqueued it throws, so an un-primed agent is
 * recorded skipped rather than silently fabricating output. Grounding returns empty text.
 * {@link #embed} returns a deterministic, content-derived unit vector (feature hashing) so similar
 * text yields similar vectors — enough for offline pgvector dedup to behave and be testable.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.ai", name = "provider", havingValue = "canned", matchIfMissing = true)
public class CannedLanguageModel implements LanguageModel {

    private static final Logger log = LoggerFactory.getLogger(CannedLanguageModel.class);
    private static final int EMBEDDING_DIMENSIONS = 768;

    private final Deque<Object> responses = new ArrayDeque<>();
    private final Deque<Grounded> grounded = new ArrayDeque<>();

    /** Primes the next {@code generate} response (test/local fixture). Returns {@code this} for chaining. */
    public CannedLanguageModel enqueue(Object response) {
        responses.addLast(response);
        return this;
    }

    /** Primes the next {@code generateGrounded} response (test/local fixture). Returns {@code this} for chaining. */
    public CannedLanguageModel enqueueGrounded(String text, String... sources) {
        grounded.addLast(new Grounded(text, List.of(sources)));
        return this;
    }

    /** Clears any primed responses — call between tests that share this singleton. */
    public void reset() {
        responses.clear();
        grounded.clear();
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
        Grounded response = grounded.pollFirst();
        // No fixture primed => empty text, which the Researcher reads as "company not identified" and
        // skips (FR-3.3) — so an un-primed grounded agent is skipped rather than fabricating research.
        return response != null ? response : new Grounded("", List.of());
    }

    /**
     * Deterministic content-derived embedding: hash each lowercased token into a bucket and L2-normalize.
     * Identical text maps to an identical vector (cosine distance 0) and text sharing tokens maps to
     * nearby vectors, which is all the offline dedup path needs. A blank string yields a zero vector.
     */
    @Override
    public float[] embed(String text) {
        float[] vector = new float[EMBEDDING_DIMENSIONS];
        if (text == null || text.isBlank()) {
            return vector;
        }
        for (String token : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (!token.isEmpty()) {
                vector[Math.floorMod(token.hashCode(), EMBEDDING_DIMENSIONS)] += 1.0f;
            }
        }
        double norm = 0.0;
        for (float v : vector) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] /= (float) norm;
            }
        }
        return vector;
    }
}
