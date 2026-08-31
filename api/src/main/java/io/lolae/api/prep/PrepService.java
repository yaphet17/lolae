package io.lolae.api.prep;

import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.prep.SignalService.PostedSignal;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Drives the Prep agent (A6). {@link #runTick()} is what the scheduled {@code prep.tick} (FR-6.1) and
 * the on-demand endpoint (FR-6.2) invoke: it posts a prep brief for every prospect with an expected
 * follow-up, then announces any newly-qualified cross-prospect signals (FR-6.3). Each brief is isolated
 * (skip-and-log, NFR-3) so one failing prospect never aborts the tick.
 */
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

    /** The scheduled, system-wide tick ({@code prep.tick}): fans out per-account (each brief/signal to its own). */
    public PrepSummary runTick() {
        int briefs = postBriefs(prospects.prepCandidates());
        return summarize(briefs, signals.postNewSignals());
    }

    /** The on-demand tick for one account (FR-6.2): only that account's candidates and signals. */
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

    /**
     * Posts a prep brief for one prospect on demand (FR-6.2), regardless of the eligibility filter. Scoped
     * to {@code accountId} so a member can only run prep for their own account's prospect.
     */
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

    /** What a prep tick did: how many prep briefs and how many cross-prospect signals were posted. */
    public record PrepSummary(int briefs, int signals) {
    }
}
