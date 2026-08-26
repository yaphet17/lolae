package io.lolae.api.integration.vertex;

import com.google.genai.Client;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Builds the Google Gen AI {@link Client} in Vertex mode — the shared Gemini transport for the ADK
 * agents (D3). Created only when {@code lolae.ai.provider=vertex}, so tests and canned/local runs never
 * construct a client and never need Google credentials.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "lolae.ai", name = "provider", havingValue = "vertex")
class VertexClientConfig {

    @Bean
    Client genAiClient(VertexProperties properties) {
        return Client.builder()
                .vertexAI(true)
                .project(properties.projectId())
                .location(properties.location())
                .build();
    }
}
