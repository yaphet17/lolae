package io.lolae.api.prep.service;

import io.lolae.api.ai.Agent;
import io.lolae.api.messaging.TeamMessage.Block;
import io.lolae.api.messaging.TeamMessage.Context;
import io.lolae.api.messaging.TeamMessage.Divider;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.prep.PrepProperties;
import io.lolae.api.prep.domain.PrepInput;
import io.lolae.api.prospect.domain.Commitment;
import io.lolae.api.prospect.domain.FeatureInterest;
import io.lolae.api.prospect.domain.Objection;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.domain.ProspectDigest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static io.lolae.api.messaging.Markdown.bullets;
import static io.lolae.api.messaging.Markdown.healthDot;
import static io.lolae.api.messaging.Markdown.orDash;

@Component
public class Prep extends Agent<PrepInput, MessageRef> {

    private final TeamMessengers messengers;
    private final PrepProperties properties;

    public Prep(TeamMessengers messengers, PrepProperties properties) {
        this.messengers = messengers;
        this.properties = properties;
    }

    @Override
    public String name() {
        return "prep";
    }

    @Override
    protected MessageRef run(PrepInput input) {
        return messengers.forAccount(input.prospect().getAccountId()).post(properties.channel(), compose(input));
    }

    private TeamMessage compose(PrepInput input) {
        Prospect prospect = input.prospect();
        ProspectDigest digest = ProspectDigest.of(prospect, properties.maxTopics(), properties.maxFeatureInterests());
        List<Block> blocks = new ArrayList<>();
        blocks.add(new Header("Prep · " + prospect.getName()));
        blocks.add(new Context("📍 Stage: *%s*   ·   %s Deal health: *%s*".formatted(
                orDash(prospect.getStage()), healthDot(prospect.getDealHealth()), orDash(prospect.getDealHealth()))));

        blocks.add(new Divider());
        blocks.add(new Section(relationshipSummary(prospect, digest)));

        String commitments = commitmentsSection(input.openCommitments());
        if (commitments != null) {
            blocks.add(new Section(commitments));
        }
        String objections = objectionsSection(input.openObjections());
        if (objections != null) {
            blocks.add(new Section(objections));
        }

        List<String> talkingPoints = talkingPoints(input, digest);
        if (!talkingPoints.isEmpty()) {
            blocks.add(new Divider());
            blocks.add(new Section("🎯 *Suggested talking points*\n" + bullets(talkingPoints)));
        }

        return new TeamMessage("Prep brief: " + prospect.getName(), blocks);
    }

    private String relationshipSummary(Prospect prospect, ProspectDigest digest) {
        List<String> parts = new ArrayList<>();
        if (!prospect.getContacts().isEmpty()) {
            parts.add(prospect.getContacts().size() + " contact(s)");
        }
        if (!digest.topics().isEmpty()) {
            String shown = String.join(", ", digest.topics());
            parts.add(digest.topicsTruncated()
                    ? "recent topics (%d of %d): %s".formatted(digest.topics().size(), digest.topicsTotal(), shown)
                    : "topics: " + shown);
        }
        if (digest.featureInterestsTotal() > 0) {
            parts.add(digest.featureInterestsTotal() + " feature interest(s)");
        }
        String body = parts.isEmpty() ? "No prior engagement detail on file." : String.join("  ·  ", parts);
        Object research = prospect.getFirmographics() == null ? null
                : prospect.getFirmographics().get("researchHighlights");
        if (research != null && !research.toString().isBlank()) {
            body += "\n" + research;
        }
        return "🤝 *Relationship*\n" + body;
    }

    private String commitmentsSection(List<Commitment> commitments) {
        if (commitments.isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (Commitment c : commitments) {
            String due = c.getDueHint() == null || c.getDueHint().isBlank() ? "" : " (" + c.getDueHint() + ")";
            lines.add("*" + c.getMadeBy() + "* — " + c.getText() + due);
        }
        return "📌 *Open commitments*\n" + bullets(lines);
    }

    private String objectionsSection(List<Objection> objections) {
        if (objections.isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (Objection o : objections) {
            lines.add("*" + o.getType() + "* — \"" + orDash(o.getQuote()) + "\"");
        }
        return "⚠️ *Unresolved objections*\n" + bullets(lines);
    }

    private List<String> talkingPoints(PrepInput input, ProspectDigest digest) {
        List<String> points = new ArrayList<>();
        for (Objection o : input.openObjections()) {
            points.add("Address the " + o.getType() + " objection");
        }
        for (Commitment c : input.openCommitments()) {
            points.add("Follow up on: " + c.getText());
        }
        for (FeatureInterest interest : digest.featureInterests()) {
            points.add("Update them on: " + interest.label());
        }
        return points;
    }
}
