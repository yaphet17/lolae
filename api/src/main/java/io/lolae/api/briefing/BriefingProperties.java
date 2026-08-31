package io.lolae.api.briefing;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.briefing")
public record BriefingProperties(@DefaultValue("#lolae-briefings") String channel) {
}
