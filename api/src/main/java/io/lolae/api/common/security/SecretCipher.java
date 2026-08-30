package io.lolae.api.common.security;

import io.lolae.api.common.config.SecurityProperties;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

/**
 * Encrypts integration credentials at rest (AES-256-GCM via {@link AesGcm}) — Slack bot tokens and Jira
 * API tokens. The 32-byte key is base64 in {@code lolae.security.token-encryption-key} (Secret Manager in
 * production). The key is required only when the cipher is actually used, so startup with no connected
 * integration stays fine; using a blank key fails fast.
 */
@Component
public class SecretCipher {

    private static final String KEY_PROPERTY = "lolae.security.token-encryption-key";

    private final SecretKey key;

    public SecretCipher(SecurityProperties properties) {
        this.key = AesGcm.parseKey(properties.tokenEncryptionKey(), KEY_PROPERTY);
    }

    public String encrypt(String plaintext) {
        return AesGcm.encrypt(requireKey(), plaintext);
    }

    public String decrypt(String encoded) {
        return AesGcm.decrypt(requireKey(), encoded);
    }

    private SecretKey requireKey() {
        if (key == null) {
            throw new LolaeException("Token encryption key (" + KEY_PROPERTY + ") is not set");
        }
        return key;
    }
}
