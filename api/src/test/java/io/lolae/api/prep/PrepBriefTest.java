package io.lolae.api.prep;

import io.lolae.api.analysis.ObjectionType;
import io.lolae.api.analysis.Party;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.prep.domain.PrepInput;
import io.lolae.api.prep.service.Prep;
import io.lolae.api.prospect.domain.Commitment;
import io.lolae.api.prospect.domain.CommitmentStatus;
import io.lolae.api.prospect.domain.Contact;
import io.lolae.api.prospect.domain.FeatureInterest;
import io.lolae.api.prospect.domain.Objection;
import io.lolae.api.prospect.domain.ObjectionStatus;
import io.lolae.api.prospect.domain.Prospect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PrepBriefTest {

    private final CapturingMessenger messenger = new CapturingMessenger();
    private final Prep prep = new Prep(account -> messenger,
            new PrepProperties("#prep", 3, "prep.tick", "prep.tick.sub", 12, 8));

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
        assertThat(header(messenger.captured)).isEqualTo("Prep · Acme");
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

    @Test
    void boundsAccumulatedMemoryFedIntoTheBrief() {
        List<String> topics = new java.util.ArrayList<>();
        List<FeatureInterest> interests = new java.util.ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            topics.add("topic-" + i);
            interests.add(new FeatureInterest("feature-" + i, "quote " + i, UUID.randomUUID()));
        }
        Prospect prospect = new Prospect().setName("Acme").setSlug("acme")
                .setStage("follow-up").setDealHealth("PROMISING")
                .setTopics(topics).setFeatureInterests(interests);

        Prep bounded = new Prep(account -> messenger,
                new PrepProperties("#prep", 3, "prep.tick", "prep.tick.sub", 5, 3));
        bounded.invoke(new PrepInput(prospect, List.of(), List.of()));

        String body = sections(messenger.captured);
        // Only the newest 5 topics are shown, with an honest "5 of 30" marker.
        assertThat(body).contains("recent topics (5 of 30)");
        assertThat(body).contains("topic-30").doesNotContain("topic-25");
        assertThat(body).contains("30 feature interest(s)");
        // Only the newest 3 feature interests become talking points.
        assertThat(body).contains("Update them on: feature-30");
        assertThat(body).doesNotContain("Update them on: feature-27");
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
