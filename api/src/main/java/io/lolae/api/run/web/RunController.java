package io.lolae.api.run.web;

import io.lolae.api.run.domain.Run;

import io.lolae.api.run.service.RunService;

import io.lolae.api.identity.domain.CurrentPrincipal;
import io.lolae.api.identity.service.IdentityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/runs")
public class RunController {

    private final RunService runService;
    private final IdentityService identity;

    public RunController(RunService runService, IdentityService identity) {
        this.runService = runService;
        this.identity = identity;
    }

    @GetMapping
    public List<RunSummary> listRuns(CurrentPrincipal principal,
                                     @RequestParam(required = false) UUID prospectId,
                                     @RequestParam(defaultValue = "50") int limit) {
        List<Run> runs = runService.recent(principal.accountId(), prospectId, limit);
        Map<UUID, String> owners = identity.displayNames(runs.stream().map(Run::getCreatedByUserId).toList());
        return runs.stream().map(run -> RunSummary.from(run, owners.get(run.getCreatedByUserId()))).toList();
    }

    @GetMapping("/{id}")
    public RunResponse getRun(CurrentPrincipal principal, @PathVariable UUID id) {
        Run run = runService.getWithActions(id, principal.accountId());
        return RunResponse.from(run, identity.displayName(run.getCreatedByUserId()));
    }
}
