package io.lolae.api.ingestion;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.ingestion")
public record IngestionProperties(
        String webhookToken,
        String bucket,
        @DefaultValue("transcripts") String objectPrefix,
        @DefaultValue("transcripts.received") String topic
) {
}
