package io.lolae.api.ingestion;

import io.lolae.api.common.exception.LolaeException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Content-hash for transcript dedup (FR-1.6), shared by the webhook/upload and Meet ingestion paths. */
public final class TranscriptHashing {

    private TranscriptHashing() {
    }

    public static String sha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new LolaeException("SHA-256 unavailable: " + e.getMessage());
        }
    }
}
