package io.lolae.api.ingestion;

import io.lolae.api.run.RunSource;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Manual transcript upload from the UI (FR-1.3). Unlike the machine webhook, this is a user-facing
 * endpoint guarded by the Identity Platform filter; it converges onto the same ingestion flow as
 * {@link TranscriptController} with source {@code UPLOAD}. The prospect is derived from the transcript
 * by the Analyst, so the request's optional prospect hint is informational only.
 */
@RestController
@RequestMapping("/v1/uploads")
public class UploadController {

    private final TranscriptService transcriptService;

    public UploadController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AcceptedResponse upload(@Valid @RequestBody TranscriptRequest request) {
        UUID runId = transcriptService.ingest(RunSource.UPLOAD, request.getContent(), request.getOccurredAt());
        return new AcceptedResponse(runId);
    }

    public record AcceptedResponse(UUID runId) {
    }
}
