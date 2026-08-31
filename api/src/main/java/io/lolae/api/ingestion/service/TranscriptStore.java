package io.lolae.api.ingestion.service;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.ingestion.IngestionProperties;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class TranscriptStore {

    private final Storage storage;
    private final IngestionProperties properties;

    public TranscriptStore(Storage storage, IngestionProperties properties) {
        this.storage = storage;
        this.properties = properties;
    }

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

    public String fetch(String uri) {
        BlobId blobId = blobIdOf(uri);
        try {
            return new String(storage.readAllBytes(blobId), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            throw new LolaeException("Failed to read transcript: " + t.getMessage()).set("uri", uri);
        }
    }

    private BlobId blobIdOf(String uri) {
        String withoutScheme = uri.startsWith("gs://") ? uri.substring("gs://".length()) : uri;
        int slash = withoutScheme.indexOf('/');
        if (slash < 0) {
            throw new LolaeException("Malformed transcript URI").set("uri", uri);
        }
        return BlobId.of(withoutScheme.substring(0, slash), withoutScheme.substring(slash + 1));
    }
}
