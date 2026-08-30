package io.lolae.api.mapping;

import com.google.firebase.auth.FirebaseToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
 * Platform filter. The queue is scoped to the caller's tenant (their connected user), so one customer only
 * ever sees and resolves their own calls. Resolving a mapping resumes the pipeline for that Meet run.
 */
@RestController
@RequestMapping("/v1/pending-mappings")
public class PendingMappingController {

    private final PendingMappingService pendingMappingService;

    public PendingMappingController(PendingMappingService pendingMappingService) {
        this.pendingMappingService = pendingMappingService;
    }

    @GetMapping
    public List<PendingMappingResponse> list(@AuthenticationPrincipal FirebaseToken user) {
        return pendingMappingService.list(tenantId(user));
    }

    @PostMapping("/{runId}/resolve")
    public ResolveMappingResponse resolve(@PathVariable UUID runId,
                                          @RequestBody ResolveMappingRequest request,
                                          @AuthenticationPrincipal FirebaseToken user) {
        return pendingMappingService.resolve(runId, request, tenantId(user));
    }

    private String tenantId(FirebaseToken user) {
        return user != null ? user.getUid() : "local-dev";
    }
}
