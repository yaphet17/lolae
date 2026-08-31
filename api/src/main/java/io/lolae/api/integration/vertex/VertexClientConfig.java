package io.lolae.api.integration.vertex;

import com.google.genai.Client;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
