package io.lolae.api.common.security;

import io.lolae.api.common.config.SecurityProperties;
import io.lolae.api.common.exception.LolaeException;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration credentials are encrypted at rest: a stored token round-trips, ciphertext is not the
 * plaintext, and a deployment with no key fails fast the moment the cipher is used (never silently).
 */
class SecretCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptDecryptRoundTrips() {
        SecretCipher cipher = new SecretCipher(new SecurityProperties(KEY));
        String secret = "xoxb-super-secret-token";

        String encrypted = cipher.encrypt(secret);

        assertThat(encrypted).isNotEqualTo(secret);
        assertThat(cipher.decrypt(encrypted)).isEqualTo(secret);
    }

    @Test
    void differentCiphertextEachTime() {
        SecretCipher cipher = new SecretCipher(new SecurityProperties(KEY));
        assertThat(cipher.encrypt("same")).isNotEqualTo(cipher.encrypt("same"));
    }

    @Test
    void blankKeyFailsFastWhenUsed() {
        SecretCipher cipher = new SecretCipher(new SecurityProperties(null));
        assertThatThrownBy(() -> cipher.encrypt("x")).isInstanceOf(LolaeException.class);
    }
}
