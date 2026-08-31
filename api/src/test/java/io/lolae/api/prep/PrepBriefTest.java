package io.lolae.api.prep;

import io.lolae.api.analysis.ObjectionType;
import io.lolae.api.analysis.Party;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.identity.UserRepository;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.prospect.Commitment;
import io.lolae.api.prospect.CommitmentStatus;
import io.lolae.api.prospect.Contact;
import io.lolae.api.prospect.FeatureInterest;
import io.lolae.api.prospect.Objection;
import io.lolae.api.prospect.ObjectionStatus;
import io.lolae.api.prospect.Prospect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A6 prep-brief composition (FR-6.2, US-4): the prep brief is a deterministic vendor-neutral
 * {@link TeamMessage}, unit-testable with no Spring context. Proves it carries the relationship summary
 * (with grounded research), the open-commitments ledger, unresolved objections, and talking points.
 */
class PrepBriefTest {

    private final CapturingMessenger messenger = new CapturingMessenger();
    // Owner-less prospects (createdByUserId null) never trigger a user lookup, so a mock repository suffices.
    private final Prep prep = new Prep(tenant -> messenger,
            new PrepProperties("#prep", 3, "prep.tick", "prep.tick.sub"),
            org.mockito.Mockito.mock(UserRepository.class));

    @Test
    void composesPrepBriefWithLedgerObjectionsAndTalkingPoints() {
        Prospect prospect = new Prospect().setName("Acme").setSlug("acme")
                .setStage("follow-up").setDealHealth("PROMISING")
                .setContacts(List.of(new Contact("Jane Doe", "VP Eng")))
                .setTopics(List.of("SSO", "rollout"))
                .setFeatureInterests(List.of(new FeatureInterest("SSO", "we need SSO", UUID.randomUUID())))
                .setFirmographics(JsonMap.of("researchHighlights", "Series B fintech, raised $40M last year."));
        Objection objection = new Objection().setProspectId(prospect.getId())
                .setType(ObjectionType.SECURITY).setQuote("we'd need SSO before we sign")
                .setStatus(ObjectionStatus.OPEN);
        Commitment commitment = new Commitment().setProspectId(prospect.getId())
                .setMadeBy(Party.US).setText("Send SOC2 report").setDueHint("this week")
                .setStatus(CommitmentStatus.OPEN);

        prep.invoke(new PrepInput(prospect, List.of(objection), List.of(commitment)));

        assertThat(messenger.channel).isEqualTo("#prep");
        assertThat(header(messenger.captured)).isEqualTo("Prep: Acme");
        String body = sections(messenger.captured);
        assertThat(body).contains("Series B fintech");
        assertThat(body).contains("Open commitments");
        assertThat(body).contains("Send SOC2 report (this week)");
        assertThat(body).contains("Unresolved objections");
        assertThat(body).contains("SECURITY");
        assertThat(body).contains("Suggested talking points");
        assertThat(body).contains("Address the SECURITY objection");
        assertThat(messenger.captured.fallbackText()).contains("Acme");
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
