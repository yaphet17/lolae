package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.auth")
public record AuthProperties(@DefaultValue("true") boolean enabled) {
}
