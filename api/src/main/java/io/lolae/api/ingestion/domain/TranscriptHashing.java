package io.lolae.api.ingestion.domain;

import io.lolae.api.common.exception.LolaeException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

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
