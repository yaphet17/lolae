package io.lolae.api.run;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Subscription the run subscriber pulls transcript-received events from. */
@ConfigurationProperties(prefix = "lolae.run")
public record RunProperties(@DefaultValue("transcripts.received.sub") String subscription) {
}
