package io.lolae.api.prep.service;

import io.lolae.api.prep.domain.PrepInput;

import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.prep.service.SignalService.PostedSignal;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.ProspectService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class PrepService {

    private static final Logger log = LoggerFactory.getLogger(PrepService.class);

    private final ProspectService prospects;
    private final Prep prep;
    private final SignalService signals;

    public PrepService(ProspectService prospects, Prep prep, SignalService signals) {
        this.prospects = prospects;
        this.prep = prep;
        this.signals = signals;
    }

    public PrepSummary runTick() {
        int briefs = postBriefs(prospects.prepCandidates());
        return summarize(briefs, signals.postNewSignals());
    }

    public PrepSummary runTick(UUID accountId) {
        int briefs = postBriefs(prospects.prepCandidates(accountId));
        return summarize(briefs, signals.postNewSignals(accountId));
    }

    private int postBriefs(List<Prospect> candidates) {
        int briefs = 0;
        for (Prospect prospect : candidates) {
            if (postBrief(prospect)) {
                briefs++;
            }
        }
        return briefs;
    }

    private PrepSummary summarize(int briefs, List<PostedSignal> posted) {
        log.info("agent=prep tick complete briefs={} signals={}", briefs, posted.size());
        return new PrepSummary(briefs, posted.size());
    }

    public MessageRef runForProspect(UUID prospectId, UUID accountId) {
        Prospect prospect = prospects.find(prospectId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Prospect not found: " + prospectId));
        return prep.invoke(input(prospect));
    }

    private boolean postBrief(Prospect prospect) {
        try {
            prep.invoke(input(prospect));
            return true;
        } catch (Throwable t) {
            log.warn("agent=prep prospect={} brief skipped reason={}", prospect.getId(), t.toString());
            return false;
        }
    }

    private PrepInput input(Prospect prospect) {
        return new PrepInput(prospect,
                prospects.openObjections(prospect.getId()),
                prospects.openCommitments(prospect.getId()));
    }

    public record PrepSummary(int briefs, int signals) {
    }
}
