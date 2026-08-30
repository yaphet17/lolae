package io.lolae.api.ingestion;

import com.google.firebase.auth.FirebaseToken;
import io.lolae.api.run.RunSource;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Manual transcript upload from the UI (FR-1.3). Unlike the machine webhook, this is a user-facing
 * endpoint guarded by the Identity Platform filter; it converges onto the same ingestion flow as
 * {@link TranscriptController} with source {@code UPLOAD}. The uploading user is the run's tenant, so its
 * actions route to that user's connected Jira/Slack. The prospect is derived from the transcript by the
 * Analyst, so the request's optional prospect hint is informational only.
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
    public AcceptedResponse upload(@AuthenticationPrincipal FirebaseToken user,
                                   @Valid @RequestBody TranscriptRequest request) {
        String tenantId = user != null ? user.getUid() : null;
        UUID runId = transcriptService.ingest(RunSource.UPLOAD, tenantId, request.getContent(),
                request.getOccurredAt());
        return new AcceptedResponse(runId);
    }

    public record AcceptedResponse(UUID runId) {
    }
}
