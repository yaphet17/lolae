package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Shared security settings. {@code tokenEncryptionKey} is a base64 32-byte AES key used to encrypt
 * integration credentials at rest (Slack bot tokens, Jira API tokens) — from Secret Manager in
 * production. It has no default on purpose: the {@code SecretCipher} that consumes it fails fast when it
 * is actually used with a blank key, so local/test startup without any connected integration stays fine.
 */
@ConfigurationProperties(prefix = "lolae.security")
public record SecurityProperties(String tokenEncryptionKey) {
}
