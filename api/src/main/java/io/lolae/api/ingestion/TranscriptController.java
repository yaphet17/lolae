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
 * Transcript ingestion webhook (FR-1.4/1.5). Machine callers authenticate with the ingestion bearer
 * token (enforced by {@code WebhookAuthFilter}); a valid post returns 202 with the run id.
 */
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
        // Machine webhook: no user session, so no account/owner — the run belongs to no account (invisible
        // to every account's UI) and its actions run on the log/dry-run adapters.
        UUID runId = transcriptService.ingest(RunSource.WEBHOOK, null, null, request.getContent(),
                request.getOccurredAt());
        return new AcceptedResponse(runId);
    }

    public record AcceptedResponse(UUID runId) {
    }
}
