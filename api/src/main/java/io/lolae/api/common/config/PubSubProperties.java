package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.pubsub")
public record PubSubProperties(@DefaultValue("false") boolean autoProvision) {
}
