package io.lolae.api.prep;

import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.prep.PrepService.PrepSummary;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * On-demand Prep triggers (FR-6.2). User-facing — guarded by the Identity Platform filter. The
 * scheduled path is {@code prep.tick} via {@link PrepSubscriber}; these let the UI run prep now.
 */
@RestController
@RequestMapping("/v1/prep")
public class PrepController {

    private final PrepService prepService;

    public PrepController(PrepService prepService) {
        this.prepService = prepService;
    }

    /** Runs a full prep tick now: prep briefs for eligible prospects + any new cross-prospect signals. */
    @PostMapping
    public PrepSummary runNow() {
        return prepService.runTick();
    }

    /** Posts a prep brief for a single prospect now (US-4). */
    @PostMapping("/prospects/{id}")
    public PrepBriefResponse runForProspect(@PathVariable UUID id) {
        MessageRef ref = prepService.runForProspect(id);
        return new PrepBriefResponse(ref.channel(), ref.ref(), ref.url());
    }

    public record PrepBriefResponse(String channel, String ref, String url) {
    }
}
