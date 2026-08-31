package io.lolae.api.run;

import io.lolae.api.identity.CurrentPrincipal;
import io.lolae.api.identity.IdentityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Run API (FR-1.5, US-7). User-facing endpoints — guarded by the Identity Platform filter and scoped to
 * the caller's account, so members see their account's runs (and only those). Each run is labelled with
 * the member who created it.
 */
@RestController
@RequestMapping("/v1/runs")
public class RunController {

    private final RunService runService;
    private final IdentityService identity;

    public RunController(RunService runService, IdentityService identity) {
        this.runService = runService;
        this.identity = identity;
    }

    /** Recent runs for the run log, optionally scoped to one prospect. */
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
