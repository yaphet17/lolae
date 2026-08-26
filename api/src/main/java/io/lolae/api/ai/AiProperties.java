package io.lolae.api.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Map;

/**
 * Agent model wiring (§2.3): a fleet-wide default model plus optional per-agent overrides, and the
 * {@code LanguageModel} provider selector. Which model serves which agent is pure configuration.
 */
@ConfigurationProperties(prefix = "lolae.ai")
public record AiProperties(
        @DefaultValue("canned") String provider,
        @DefaultValue("gemini-3.5-flash") String defaultModel,
        @DefaultValue Map<String, Agent> agents
) {

    public record Agent(String model, String grounding) {
    }

    /** Resolved model for an agent: its override if present, otherwise the fleet default. */
    public String modelFor(String agent) {
        Agent config = agents.get(agent);
        return config != null && config.model() != null ? config.model() : defaultModel;
    }
}
