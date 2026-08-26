package io.lolae.api.ingestion;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Webhook payload for a finished transcript (FR-1.4). Mutable request bean with fluent setters. */
public class TranscriptRequest {

    @NotBlank(message = "content must not be blank")
    private String content;

    private String prospectSlug;

    private Instant occurredAt;

    public String getContent() {
        return content;
    }

    public TranscriptRequest setContent(String content) {
        this.content = content;
        return this;
    }

    public String getProspectSlug() {
        return prospectSlug;
    }

    public TranscriptRequest setProspectSlug(String prospectSlug) {
        this.prospectSlug = prospectSlug;
        return this;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public TranscriptRequest setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
        return this;
    }
}
