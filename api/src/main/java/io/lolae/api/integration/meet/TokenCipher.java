package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.common.security.AesGcm;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

/**
 * Encrypts OAuth refresh tokens at rest (AES-256-GCM via {@link AesGcm}). The 32-byte key is base64 in
 * {@code lolae.meet.token-encryption-key} (Secret Manager in production). The key is required only when the
 * cipher is actually used, so local/test startup without a Meet connection stays fine; blank-key use fails
 * fast.
 */
@Component
public class TokenCipher {

    private static final String KEY_PROPERTY = "lolae.meet.token-encryption-key";

    private final SecretKey key;

    public TokenCipher(MeetProperties properties) {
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
            throw new LolaeException("Meet token encryption key (" + KEY_PROPERTY + ") is not set");
        }
        return key;
    }
}
