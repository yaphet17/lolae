package io.lolae.api.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Selects the {@code TeamMessenger} adapter. {@code slack} in production, {@code log} otherwise. */
@ConfigurationProperties(prefix = "lolae.messenger")
public record MessengerProperties(@DefaultValue("log") String provider) {
}
