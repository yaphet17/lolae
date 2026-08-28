package io.lolae.api.prep;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Prep-agent wiring (A6, FR-6): the channel prep briefs and cross-prospect signals post to, the minimum
 * number of prospects that makes a feature a cross-prospect signal (FR-6.3, default 3), and the Pub/Sub
 * topic + subscription the scheduled {@code prep.tick} arrives on (FR-6.1).
 */
@ConfigurationProperties(prefix = "lolae.prep")
public record PrepProperties(
        @DefaultValue("#lolae-briefings") String channel,
        @DefaultValue("3") int signalThreshold,
        @DefaultValue("prep.tick") String topic,
        @DefaultValue("prep.tick.sub") String subscription
) {
}
