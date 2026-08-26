package io.lolae.api.ai;

import java.util.List;

/**
 * Domain-owned port for large-language-model access (DC-2). Agents depend only on this; Vertex/Spring
 * AI types never leak past the adapter. Methods are capability-oriented — the adapter maps them onto
 * the underlying SDK. Phase 1 ships only the {@code canned} adapter; the Vertex adapter arrives in
 * Phase 2.
 */
public interface LanguageModel {

    /** Structured generation: the model returns JSON conforming to {@code type}, deserialized to it. */
    <T> T generate(String model, String prompt, Class<T> type);

    /** Grounded generation: free text plus the source URLs the answer was grounded in (FR-3). */
    Grounded generateGrounded(String model, String prompt);

    /** Embedding vector for semantic dedup / signal matching (FR-5.1, FR-6.3). */
    float[] embed(String text);

    record Grounded(String text, List<String> sources) {
    }
}
