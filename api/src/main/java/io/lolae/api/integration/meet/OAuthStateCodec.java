package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * Signs the OAuth {@code state} parameter so the callback is bound to the user who started the flow and
 * cannot be forged or replayed (CSRF). State is {@code base64url(ownerId|expiryEpoch).base64url(hmac)},
 * HMAC-SHA256 over the payload with the Meet token key. Verification is constant-time and expiry-checked.
 */
@Component
public class OAuthStateCodec {

    private static final Duration TTL = Duration.ofMinutes(10);
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] keyBytes;
    private final Clock clock;

    public OAuthStateCodec(MeetProperties properties, Clock clock) {
        String key = properties.tokenEncryptionKey();
        this.keyBytes = key == null || key.isBlank() ? null : key.trim().getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    public String issue(String ownerId) {
        long expiry = Instant.now(clock).plus(TTL).getEpochSecond();
        String payload = ownerId + "|" + expiry;
        String encodedPayload = ENCODER.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encodedPayload + "." + ENCODER.encodeToString(sign(encodedPayload));
    }

    /** Verifies signature + expiry and returns the ownerId the state was issued for. */
    public String verify(String state) {
        if (state == null || !state.contains(".")) {
            throw new BadRequestException("Invalid OAuth state");
        }
        int dot = state.indexOf('.');
        String encodedPayload = state.substring(0, dot);
        byte[] presented = DECODER.decode(state.substring(dot + 1));
        if (!MessageDigest.isEqual(sign(encodedPayload), presented)) {
            throw new BadRequestException("OAuth state signature mismatch");
        }
        String payload = new String(DECODER.decode(encodedPayload), StandardCharsets.UTF_8);
        String[] parts = payload.split("\\|", 2);
        if (parts.length != 2) {
            throw new BadRequestException("Malformed OAuth state");
        }
        if (Long.parseLong(parts[1]) < Instant.now(clock).getEpochSecond()) {
            throw new BadRequestException("OAuth state expired");
        }
        return parts[0];
    }

    private byte[] sign(String payload) {
        if (keyBytes == null) {
            throw new LolaeException("Meet token encryption key (lolae.meet.token-encryption-key) is not set");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keyBytes, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new LolaeException("Failed to sign OAuth state: " + e.getMessage());
        }
    }
}
