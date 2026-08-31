package io.lolae.api.prep;

import io.lolae.api.ai.Agent;
import io.lolae.api.identity.User;
import io.lolae.api.identity.UserRepository;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Block;
import io.lolae.api.messaging.TeamMessage.Context;
import io.lolae.api.messaging.TeamMessage.Divider;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.prospect.Commitment;
import io.lolae.api.prospect.FeatureInterest;
import io.lolae.api.prospect.Objection;
import io.lolae.api.prospect.Prospect;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static io.lolae.api.messaging.Markdown.bullets;
import static io.lolae.api.messaging.Markdown.orDash;

/**
 * A6 — the Prep agent. For a prospect with an expected follow-up, composes a pre-call prep brief
 * (FR-6.2): relationship summary, open commitments (the ledger view, US-4), unresolved objections, and
 * suggested talking points, then posts it via the {@link TeamMessenger} port. Composition is
 * deterministic (no model call), like the Briefing agent (A5), so it is fully testable offline.
 */
@Component
public class Prep extends Agent<PrepInput, MessageRef> {

    private final TeamMessengers messengers;
    private final PrepProperties properties;
    private final UserRepository users;

    public Prep(TeamMessengers messengers, PrepProperties properties, UserRepository users) {
        this.messengers = messengers;
        this.properties = properties;
        this.users = users;
    }

    @Override
    public String name() {
        return "prep";
    }

    @Override
    protected MessageRef run(PrepInput input) {
        // Multi-tenant: post to the prospect owner's connected Slack (or the log adapter when unconnected).
        // Integrations are still keyed by the owner's Identity Platform uid; the generic account/user
        // connection store replaces this bridge in the next phase.
        return messengers.forTenant(ownerConnectionKey(input.prospect())).post(properties.channel(), compose(input));
    }

    private String ownerConnectionKey(Prospect prospect) {
        return prospect.getCreatedByUserId() == null ? null
                : users.findById(prospect.getCreatedByUserId()).map(User::getAuthProviderId).orElse(null);
    }

    private TeamMessage compose(PrepInput input) {
        Prospect prospect = input.prospect();
        List<Block> blocks = new ArrayList<>();
        blocks.add(new Header("Prep: " + prospect.getName()));
        blocks.add(new Context("Stage: %s  ·  Deal health: %s".formatted(
                orDash(prospect.getStage()), orDash(prospect.getDealHealth()))));

        blocks.add(new Section(relationshipSummary(prospect)));

        String commitments = commitmentsSection(input.openCommitments());
        if (commitments != null) {
            blocks.add(new Section(commitments));
        }
        String objections = objectionsSection(input.openObjections());
        if (objections != null) {
            blocks.add(new Section(objections));
        }

        List<String> talkingPoints = talkingPoints(input);
        if (!talkingPoints.isEmpty()) {
            blocks.add(new Divider());
            blocks.add(new Section("*Suggested talking points*\n" + bullets(talkingPoints)));
        }

        return new TeamMessage("Prep brief: " + prospect.getName(), blocks);
    }

    private String relationshipSummary(Prospect prospect) {
        List<String> parts = new ArrayList<>();
        if (!prospect.getContacts().isEmpty()) {
            parts.add(prospect.getContacts().size() + " contact(s)");
        }
        if (!prospect.getTopics().isEmpty()) {
            parts.add("topics: " + String.join(", ", prospect.getTopics()));
        }
        if (!prospect.getFeatureInterests().isEmpty()) {
            parts.add(prospect.getFeatureInterests().size() + " feature interest(s)");
        }
        String body = parts.isEmpty() ? "No prior engagement detail on file." : String.join("  ·  ", parts);
        Object research = prospect.getFirmographics() == null ? null
                : prospect.getFirmographics().get("researchHighlights");
        if (research != null && !research.toString().isBlank()) {
            body += "\n" + research;
        }
        return "*Relationship*\n" + body;
    }

    private String commitmentsSection(List<Commitment> commitments) {
        if (commitments.isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (Commitment c : commitments) {
            String due = c.getDueHint() == null || c.getDueHint().isBlank() ? "" : " (" + c.getDueHint() + ")";
            lines.add(c.getMadeBy() + ": " + c.getText() + due);
        }
        return "*Open commitments*\n" + bullets(lines);
    }

    private String objectionsSection(List<Objection> objections) {
        if (objections.isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (Objection o : objections) {
            lines.add(o.getType() + ": \"" + orDash(o.getQuote()) + "\"");
        }
        return "*Unresolved objections*\n" + bullets(lines);
    }

    private List<String> talkingPoints(PrepInput input) {
        List<String> points = new ArrayList<>();
        for (Objection o : input.openObjections()) {
            points.add("Address the " + o.getType() + " objection");
        }
        for (Commitment c : input.openCommitments()) {
            points.add("Follow up on: " + c.getText());
        }
        for (FeatureInterest interest : input.prospect().getFeatureInterests()) {
            points.add("Update them on: " + interest.label());
        }
        return points;
    }
}
