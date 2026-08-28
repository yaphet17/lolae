package io.lolae.api.run;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Run API (FR-1.5, US-7). User-facing endpoints — guarded by the Identity Platform filter. */
@RestController
@RequestMapping("/v1/runs")
public class RunController {

    private final RunService runService;

    public RunController(RunService runService) {
        this.runService = runService;
    }

    /** Recent runs for the run log, optionally scoped to one prospect. */
    @GetMapping
    public List<RunSummary> listRuns(@RequestParam(required = false) UUID prospectId,
                                     @RequestParam(defaultValue = "50") int limit) {
        return runService.recent(prospectId, limit).stream().map(RunSummary::from).toList();
    }

    @GetMapping("/{id}")
    public RunResponse getRun(@PathVariable UUID id) {
        return RunResponse.from(runService.getWithActions(id));
    }
}
