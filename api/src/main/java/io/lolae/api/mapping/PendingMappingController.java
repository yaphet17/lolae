package io.lolae.api.mapping;

import io.lolae.api.identity.CurrentPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Pending-mapping queue and one-click resolve (FR-1.7, US-3). User-facing — guarded by the Identity
 * Platform filter. The queue is scoped to the caller's account, so members see and resolve their account's
 * calls (and only those). Resolving a mapping resumes the pipeline for that Meet run.
 */
@RestController
@RequestMapping("/v1/pending-mappings")
public class PendingMappingController {

    private final PendingMappingService pendingMappingService;

    public PendingMappingController(PendingMappingService pendingMappingService) {
        this.pendingMappingService = pendingMappingService;
    }

    @GetMapping
    public List<PendingMappingResponse> list(CurrentPrincipal principal) {
        return pendingMappingService.list(principal.accountId());
    }

    @PostMapping("/{runId}/resolve")
    public ResolveMappingResponse resolve(@PathVariable UUID runId,
                                          @RequestBody ResolveMappingRequest request,
                                          CurrentPrincipal principal) {
        return pendingMappingService.resolve(runId, request, principal.accountId(), principal.userId());
    }
}
