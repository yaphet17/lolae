package io.lolae.api.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Map;

@ConfigurationProperties(prefix = "lolae.ai")
public record AiProperties(
        @DefaultValue("canned") String provider,
        @DefaultValue("gemini-3.5-flash") String defaultModel,
        @DefaultValue Map<String, Agent> agents
) {

    public record Agent(String model, String grounding) {
    }

    public String modelFor(String agent) {
        Agent config = agents.get(agent);
        return config != null && config.model() != null ? config.model() : defaultModel;
    }
}
