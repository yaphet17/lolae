package io.lolae.api.prep;

import io.lolae.api.identity.CurrentPrincipal;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.prep.PrepService.PrepSummary;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * On-demand Prep triggers (FR-6.2). User-facing — guarded by the Identity Platform filter and scoped to the
 * caller's account. The scheduled, system-wide path is {@code prep.tick} via {@link PrepSubscriber}; these
 * let the UI run prep now for its own account.
 */
@RestController
@RequestMapping("/v1/prep")
public class PrepController {

    private final PrepService prepService;

    public PrepController(PrepService prepService) {
        this.prepService = prepService;
    }

    /** Runs a prep tick now for the caller's account: prep briefs + any new cross-prospect signals. */
    @PostMapping
    public PrepSummary runNow(CurrentPrincipal principal) {
        return prepService.runTick(principal.accountId());
    }

    /** Posts a prep brief for a single prospect in the caller's account now (US-4). */
    @PostMapping("/prospects/{id}")
    public PrepBriefResponse runForProspect(@PathVariable UUID id, CurrentPrincipal principal) {
        MessageRef ref = prepService.runForProspect(id, principal.accountId());
        return new PrepBriefResponse(ref.channel(), ref.ref(), ref.url());
    }

    public record PrepBriefResponse(String channel, String ref, String url) {
    }
}
