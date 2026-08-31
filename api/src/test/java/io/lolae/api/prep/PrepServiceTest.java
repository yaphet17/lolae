package io.lolae.api.prep;

import io.lolae.api.identity.UserRepository;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.prep.PrepService.PrepSummary;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A6 skip-and-log (NFR-3): one prospect whose prep brief fails must not abort the tick — the remaining
 * prospects still get briefs and signals still post. Unit test with a real Prep agent over a messenger
 * that fails the first post; the collaborators are stubbed, so no Spring context or network.
 */
class PrepServiceTest {

    @Test
    void oneFailingProspectDoesNotAbortTheTick() {
        ProspectService prospects = mock(ProspectService.class);
        SignalService signals = mock(SignalService.class);
        Prospect first = new Prospect().setName("Alpha").setSlug("alpha");
        Prospect second = new Prospect().setName("Beta").setSlug("beta");
        when(prospects.prepCandidates()).thenReturn(List.of(first, second));
        when(prospects.openObjections(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(prospects.openCommitments(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(signals.postNewSignals()).thenReturn(List.of());

        FailFirstMessenger messenger = new FailFirstMessenger();
        Prep prep = new Prep(tenant -> messenger, new PrepProperties("#prep", 3, "prep.tick", "prep.tick.sub"),
                mock(UserRepository.class));

        PrepSummary summary = new PrepService(prospects, prep, signals).runTick();

        assertThat(summary.briefs()).isEqualTo(1);   // Beta posted; Alpha was skipped-and-logged
        assertThat(messenger.attempts).isEqualTo(2); // the tick attempted both, not just up to the failure
    }

    private static final class FailFirstMessenger implements TeamMessenger {
        private int attempts;

        @Override
        public MessageRef post(String channel, TeamMessage message) {
            if (++attempts == 1) {
                throw new RuntimeException("messenger down");
            }
            return new MessageRef(channel, "ts", "https://slack/ts");
        }
    }
}
