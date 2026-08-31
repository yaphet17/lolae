package io.lolae.api.mapping.web;

import io.lolae.api.identity.domain.CurrentPrincipal;
import io.lolae.api.mapping.service.PendingMappingService;
import io.lolae.api.run.domain.Run;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/pending-mappings")
public class PendingMappingController {

    private final PendingMappingService pendingMappingService;

    public PendingMappingController(PendingMappingService pendingMappingService) {
        this.pendingMappingService = pendingMappingService;
    }

    @GetMapping
    public List<PendingMappingResponse> list(CurrentPrincipal principal) {
        return pendingMappingService.list(principal.accountId()).stream()
                .map(PendingMappingResponse::from)
                .toList();
    }

    @PostMapping("/{runId}/resolve")
    public ResolveMappingResponse resolve(@PathVariable UUID runId,
                                          @RequestBody ResolveMappingRequest request,
                                          CurrentPrincipal principal) {
        Run bound = pendingMappingService.resolve(runId, request.getProspectId(),
                request.getNewProspectName(), principal.accountId(), principal.userId());
        return new ResolveMappingResponse(bound.getId(), bound.getProspectId(), bound.getStatus());
    }
}
