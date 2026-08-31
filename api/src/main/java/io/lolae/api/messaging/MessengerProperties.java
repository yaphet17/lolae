package io.lolae.api.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.messenger")
public record MessengerProperties(@DefaultValue("log") String provider) {
}
