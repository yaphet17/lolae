package io.lolae.api.briefing;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Where the per-run briefing (A5) is posted. The channel is a neutral name the messenger adapter maps. */
@ConfigurationProperties(prefix = "lolae.briefing")
public record BriefingProperties(@DefaultValue("#lolae-briefings") String channel) {
}
