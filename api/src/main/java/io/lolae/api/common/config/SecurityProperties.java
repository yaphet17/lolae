package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "lolae.security")
public record SecurityProperties(String tokenEncryptionKey) {
}
