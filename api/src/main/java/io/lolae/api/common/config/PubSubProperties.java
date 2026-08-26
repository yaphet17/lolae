package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * When {@code auto-provision} is true (local emulator), the app creates its topics/subscriptions on
 * startup. In production these are Terraform-managed, so it stays false.
 */
@ConfigurationProperties(prefix = "lolae.pubsub")
public record PubSubProperties(@DefaultValue("false") boolean autoProvision) {
}
