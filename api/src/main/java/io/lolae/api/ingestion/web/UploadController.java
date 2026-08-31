package io.lolae.api.ingestion.web;

import io.lolae.api.ingestion.service.TranscriptService;

import io.lolae.api.identity.domain.CurrentPrincipal;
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
@RequestMapping("/v1/uploads")
public class UploadController {

    private final TranscriptService transcriptService;

    public UploadController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AcceptedResponse upload(CurrentPrincipal principal,
                                   @Valid @RequestBody TranscriptRequest request) {
        UUID runId = transcriptService.ingest(RunSource.UPLOAD, principal.accountId(), principal.userId(),
                request.getContent(), request.getOccurredAt());
        return new AcceptedResponse(runId);
    }

    public record AcceptedResponse(UUID runId) {
    }
}
