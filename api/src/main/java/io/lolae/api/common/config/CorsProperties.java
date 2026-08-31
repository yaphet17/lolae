package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties(prefix = "lolae.cors")
public record CorsProperties(@DefaultValue("*") List<String> allowedOrigins) {

    // "*" must go through allowedOriginPatterns — Spring rejects a literal "*" origin with credentials.
    public boolean allowsAnyOrigin() {
        return allowedOrigins.contains("*");
    }
}
