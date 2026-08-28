package io.lolae.api.prospect;

import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.run.RunService;
import io.lolae.api.run.RunSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Prospect read API (FR-7, US-7). User-facing — guarded by the Identity Platform filter. */
@RestController
@RequestMapping("/v1/prospects")
public class ProspectController {

    private final ProspectService prospectService;
    private final RunService runService;

    public ProspectController(ProspectService prospectService, RunService runService) {
        this.prospectService = prospectService;
        this.runService = runService;
    }

    /** Prospect list, or autocomplete when {@code q} is supplied. */
    @GetMapping
    public List<ProspectSummary> list(@RequestParam(required = false) String q) {
        return prospectService.list(q).stream().map(ProspectSummary::from).toList();
    }

    @GetMapping("/{id}")
    public ProspectDetail get(@PathVariable UUID id) {
        Prospect prospect = prospectService.find(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prospect not found: " + id));
        List<RunSummary> runs = runService.recent(id, 50).stream().map(RunSummary::from).toList();
        return ProspectDetail.of(prospect,
                prospectService.objectionsFor(id), prospectService.commitmentsFor(id), runs);
    }
}
