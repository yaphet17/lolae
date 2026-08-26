package io.lolae.api.ingestion;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Stores raw transcripts in GCS in every environment (D10). The object key is the content hash, so
 * the same transcript always lands at the same key; Postgres keeps only the URI + hash (SRS §7).
 */
@Component
public class TranscriptStore {

    private final Storage storage;
    private final IngestionProperties properties;

    public TranscriptStore(Storage storage, IngestionProperties properties) {
        this.storage = storage;
        this.properties = properties;
    }

    /** Writes the transcript and returns its {@code gs://} URI. */
    public String store(String transcriptHash, String content) {
        String objectName = properties.objectPrefix() + "/" + transcriptHash + ".txt";
        BlobId blobId = BlobId.of(properties.bucket(), objectName);
        BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                .setContentType("text/plain; charset=utf-8")
                .build();
        try {
            storage.create(blobInfo, content.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) {
            throw new LolaeException("Failed to store transcript: " + t.getMessage())
                    .set("bucket", properties.bucket()).set("object", objectName);
        }
        return "gs://" + properties.bucket() + "/" + objectName;
    }
}
