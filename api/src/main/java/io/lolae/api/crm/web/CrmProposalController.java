package io.lolae.api.crm.web;

import io.lolae.api.crm.CrmSyncService;
import io.lolae.api.identity.domain.CurrentPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/crm/proposals")
public class CrmProposalController {

    private final CrmSyncService crmSyncService;

    public CrmProposalController(CrmSyncService crmSyncService) {
        this.crmSyncService = crmSyncService;
    }

    @GetMapping
    public List<CrmProposalResponse> list(CurrentPrincipal principal) {
        return crmSyncService.pending(principal.accountId()).stream()
                .map(CrmProposalResponse::from)
                .toList();
    }

    @PostMapping("/{id}/apply")
    public CrmProposalResponse apply(@PathVariable UUID id, @RequestBody(required = false) ApplyProposalRequest request,
                                     CurrentPrincipal principal) {
        List<String> keys = request == null ? null : request.getKeys();
        return CrmProposalResponse.from(
                crmSyncService.apply(id, keys, principal.accountId(), principal.userId()));
    }

    @PostMapping("/{id}/reject")
    public CrmProposalResponse reject(@PathVariable UUID id, CurrentPrincipal principal) {
        return CrmProposalResponse.from(
                crmSyncService.reject(id, principal.accountId(), principal.userId()));
    }
}
