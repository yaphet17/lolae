package io.lolae.api.integration.vertex;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Vertex AI settings for the Gemini adapter (bound only when {@code lolae.ai.provider=vertex}). Project
 * and location select the Vertex endpoint; credentials come from Application Default Credentials on
 * Cloud Run. {@code embeddingModel} names the embedding model used by {@link VertexGeminiLanguageModel#embed}.
 */
@ConfigurationProperties(prefix = "lolae.ai.vertex")
public record VertexProperties(
        String projectId,
        @DefaultValue("us-central1") String location,
        @DefaultValue("text-embedding-005") String embeddingModel
) {
}
