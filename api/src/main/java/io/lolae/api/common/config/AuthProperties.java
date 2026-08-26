package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * User-auth toggle. When enabled (production default), user-facing endpoints require a verified
 * Google Identity Platform ID token; disabled locally so the pipeline demo runs without ADC.
 */
@ConfigurationProperties(prefix = "lolae.auth")
public record AuthProperties(@DefaultValue("true") boolean enabled) {
}
