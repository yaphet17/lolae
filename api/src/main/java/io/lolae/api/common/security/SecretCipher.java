package io.lolae.api.common.security;

import io.lolae.api.common.config.SecurityProperties;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Encrypts integration credentials at rest (AES-256-GCM) — Slack bot tokens and Jira API tokens. The
 * 32-byte key is base64 in {@code lolae.security.token-encryption-key} (Secret Manager in production).
 * Ciphertext is {@code base64(iv || ciphertext+tag)}. The key is required only when the cipher is
 * actually used, so startup with no connected integration stays fine; using a blank key fails fast.
 */
@Component
public class SecretCipher {

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKey key;

    public SecretCipher(SecurityProperties properties) {
        this.key = buildKey(properties.tokenEncryptionKey());
    }

    public String encrypt(String plaintext) {
        try {
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, requireKey(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ciphertext, 0, out, iv.length, ciphertext.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (LolaeException e) {
            throw e;
        } catch (Exception e) {
            throw new LolaeException("Failed to encrypt secret: " + e.getMessage());
        }
    }

    public String decrypt(String encoded) {
        try {
            byte[] all = Base64.getDecoder().decode(encoded);
            byte[] iv = Arrays.copyOfRange(all, 0, IV_BYTES);
            byte[] ciphertext = Arrays.copyOfRange(all, IV_BYTES, all.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, requireKey(), new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (LolaeException e) {
            throw e;
        } catch (Exception e) {
            throw new LolaeException("Failed to decrypt secret: " + e.getMessage());
        }
    }

    private SecretKey requireKey() {
        if (key == null) {
            throw new LolaeException("Token encryption key (lolae.security.token-encryption-key) is not set");
        }
        return key;
    }

    private SecretKey buildKey(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            return null;
        }
        byte[] raw = Base64.getDecoder().decode(base64Key.trim());
        if (raw.length != 32) {
            throw new IllegalStateException("lolae.security.token-encryption-key must be a base64 32-byte key");
        }
        return new SecretKeySpec(raw, "AES");
    }
}
