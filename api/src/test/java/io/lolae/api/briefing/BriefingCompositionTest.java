package io.lolae.api.briefing;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.backlog.BacklogResult;
import io.lolae.api.backlog.BacklogResult.Action;
import io.lolae.api.backlog.BacklogResult.TicketOutcome;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.prospect.Deltas;
import io.lolae.api.prospect.Prospect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A5 composition (FR-5.2): the briefing is a deterministic vendor-neutral {@link TeamMessage}, so it is
 * unit-testable with no Spring context or network. Proves the header, deltas, action items, Jira links,
 * and — when a step was skipped — the "what could not be done" section (NFR-3), plus the graceful
 * unanalyzable-run briefing.
 */
class BriefingCompositionTest {

    private final CapturingMessenger messenger = new CapturingMessenger();
    private final Briefing briefing = new Briefing(tenant -> messenger, new BriefingProperties("#test"));

    @Test
    void composesFullBriefingWithDeltasTicketsAndSkippedSteps() {
        Prospect prospect = new Prospect().setName("Acme").setSlug("acme")
                .setStage("follow-up").setDealHealth("STRONG");
        CallAnalysis analysis = new CallAnalysis("Acme", CallType.FOLLOW_UP, List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(),
                List.of(new CallAnalysis.ActionItem("Sam", "Send SOC2 report", "this week", "I'll send it")),
                DealHealth.STRONG, "Follow-up went well.");
        Deltas deltas = new Deltas(false, List.of("rollout"), List.of("SSO"),
                List.of("SECURITY: needs SSO before signing"), List.of("PRICING not raised — likely resolved"),
                List.of("US: send SOC2"), List.of(), "discovery", "follow-up");
        BacklogResult backlog = new BacklogResult(List.of(
                new TicketOutcome("SSO", Action.CREATED, "ACME-1", "https://acme.atlassian.net/browse/ACME-1")));

        briefing.invoke(new BriefingInput(null, prospect, analysis, deltas, backlog,
                "Acme is a Series B fintech; recently raised $40M.", List.of("Prep")));

        assertThat(messenger.channel).isEqualTo("#test");
        assertThat(header(messenger.captured)).isEqualTo("Acme");
        String body = sections(messenger.captured);
        assertThat(body).contains("Follow-up went well.");
        assertThat(body).contains("Acme is a Series B fintech");
        assertThat(body).contains("SECURITY: needs SSO before signing");
        assertThat(body).contains("PRICING not raised");
        assertThat(body).contains("Send SOC2 report");
        assertThat(body).contains("[ACME-1](https://acme.atlassian.net/browse/ACME-1)");
        assertThat(body).contains("What could not be done");
        assertThat(body).contains("Prep step was skipped");
        assertThat(messenger.captured.fallbackText()).contains("Acme");
    }

    @Test
    void unanalyzableRunStillPostsAGap() {
        briefing.invoke(new BriefingInput(null, null, null, null, null, null,
                List.of("Analyst", "Memory", "Backlog")));

        assertThat(header(messenger.captured)).isEqualTo("Unattributed call");
        assertThat(sections(messenger.captured)).contains("What could not be done");
    }

    private String header(TeamMessage message) {
        return message.blocks().stream().filter(b -> b instanceof Header)
                .map(b -> ((Header) b).text()).findFirst().orElse(null);
    }

    private String sections(TeamMessage message) {
        StringBuilder sb = new StringBuilder();
        for (TeamMessage.Block block : message.blocks()) {
            if (block instanceof Section section) {
                sb.append(section.markdown()).append('\n');
            }
        }
        return sb.toString();
    }

    private static final class CapturingMessenger implements TeamMessenger {
        private String channel;
        private TeamMessage captured;

        @Override
        public MessageRef post(String channel, TeamMessage message) {
            this.channel = channel;
            this.captured = message;
            return new MessageRef(channel, "ts-1", "https://slack/ts-1");
        }
    }
}
