package io.lolae.api.prep;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.prep")
public record PrepProperties(
        @DefaultValue("#lolae-briefings") String channel,
        @DefaultValue("3") int signalThreshold,
        @DefaultValue("prep.tick") String topic,
        @DefaultValue("prep.tick.sub") String subscription,
        @DefaultValue("12") int maxTopics,
        @DefaultValue("8") int maxFeatureInterests
) {
}
