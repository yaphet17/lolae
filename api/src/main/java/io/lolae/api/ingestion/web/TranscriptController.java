package io.lolae.api.ingestion.web;

import io.lolae.api.ingestion.service.TranscriptService;

import io.lolae.api.run.domain.RunSource;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/v1/transcripts")
public class TranscriptController {

    private final TranscriptService transcriptService;

    public TranscriptController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AcceptedResponse ingest(@Valid @RequestBody TranscriptRequest request) {
        // Machine webhook: no user session, so the run belongs to no account and stays invisible to the UI.
        UUID runId = transcriptService.ingest(RunSource.WEBHOOK, null, null, request.getContent(),
                request.getOccurredAt());
        return new AcceptedResponse(runId);
    }

    public record AcceptedResponse(UUID runId) {
    }
}
