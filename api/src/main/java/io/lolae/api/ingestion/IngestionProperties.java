package io.lolae.api.ingestion;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Ingestion wiring: the machine bearer token guarding the webhook (FR-1.4, no YAML default so a
 * missing one fails fast), the GCS bucket raw transcripts land in (D10), the object-key prefix,
 * and the Pub/Sub topic the pipeline is triggered through.
 */
@ConfigurationProperties(prefix = "lolae.ingestion")
public record IngestionProperties(
        String webhookToken,
        String bucket,
        @DefaultValue("transcripts") String objectPrefix,
        @DefaultValue("transcripts.received") String topic
) {
}
