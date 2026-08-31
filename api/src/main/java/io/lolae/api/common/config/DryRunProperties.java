package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae")
public record DryRunProperties(@DefaultValue("false") boolean dryRun) {
}
