package io.lolae.api.prep.web;

import io.lolae.api.prep.service.PrepService;

import io.lolae.api.identity.domain.CurrentPrincipal;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.prep.service.PrepService.PrepSummary;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/v1/prep")
public class PrepController {

    private final PrepService prepService;

    public PrepController(PrepService prepService) {
        this.prepService = prepService;
    }

    @PostMapping
    public PrepSummary runNow(CurrentPrincipal principal) {
        return prepService.runTick(principal.accountId());
    }

    @PostMapping("/prospects/{id}")
    public PrepBriefResponse runForProspect(@PathVariable UUID id, CurrentPrincipal principal) {
        MessageRef ref = prepService.runForProspect(id, principal.accountId());
        return new PrepBriefResponse(ref.channel(), ref.ref(), ref.url());
    }

    public record PrepBriefResponse(String channel, String ref, String url) {
    }
}
