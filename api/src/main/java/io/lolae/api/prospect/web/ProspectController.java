package io.lolae.api.prospect.web;

import io.lolae.api.prospect.domain.Prospect;

import io.lolae.api.prospect.service.ProspectService;

import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.identity.domain.CurrentPrincipal;
import io.lolae.api.identity.service.IdentityService;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.service.RunService;
import io.lolae.api.run.web.RunSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/prospects")
public class ProspectController {

    private final ProspectService prospectService;
    private final RunService runService;
    private final IdentityService identity;

    public ProspectController(ProspectService prospectService, RunService runService, IdentityService identity) {
        this.prospectService = prospectService;
        this.runService = runService;
        this.identity = identity;
    }

    @GetMapping
    public List<ProspectSummary> list(CurrentPrincipal principal, @RequestParam(required = false) String q) {
        List<Prospect> prospects = prospectService.list(principal.accountId(), q);
        Map<UUID, String> owners = identity.displayNames(
                prospects.stream().map(Prospect::getCreatedByUserId).toList());
        return prospects.stream()
                .map(p -> ProspectSummary.from(p, owners.get(p.getCreatedByUserId())))
                .toList();
    }

    @GetMapping("/{id}")
    public ProspectDetail get(CurrentPrincipal principal, @PathVariable UUID id) {
        Prospect prospect = prospectService.find(id, principal.accountId())
                .orElseThrow(() -> new ResourceNotFoundException("Prospect not found: " + id));
        List<Run> runEntities = runService.recent(principal.accountId(), id, 50);
        Map<UUID, String> owners = identity.displayNames(
                runEntities.stream().map(Run::getCreatedByUserId).toList());
        List<RunSummary> runs = runEntities.stream()
                .map(run -> RunSummary.from(run, owners.get(run.getCreatedByUserId())))
                .toList();
        return ProspectDetail.of(prospect, identity.displayName(prospect.getCreatedByUserId()),
                prospectService.objectionsFor(id), prospectService.commitmentsFor(id), runs);
    }
}
