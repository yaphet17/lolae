package io.lolae.api.briefing;

import io.lolae.api.ai.Agent;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.backlog.BacklogResult;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Block;
import io.lolae.api.messaging.TeamMessage.Context;
import io.lolae.api.messaging.TeamMessage.Divider;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.prospect.Deltas;
import io.lolae.api.prospect.Prospect;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A5 — the Briefing agent. Composes one skimmable per-run briefing (FR-5.2) as a vendor-neutral
 * {@link TeamMessage} — prospect header, what's new, deltas vs. prior calls, action items, the Jira
 * tickets A4 created/updated, recommended next steps, and a "what could not be done" note when a step
 * was skipped (NFR-3) — and posts it via the {@link TeamMessenger} port. Composition is deterministic
 * (no model call), so the briefing is fully testable offline; the Slack adapter renders it to Block Kit.
 */
@Component
public class Briefing extends Agent<BriefingInput, MessageRef> {

    private final TeamMessenger messenger;
    private final BriefingProperties properties;

    public Briefing(TeamMessenger messenger, BriefingProperties properties) {
        this.messenger = messenger;
        this.properties = properties;
    }

    @Override
    public String name() {
        return "briefing";
    }

    @Override
    protected MessageRef run(BriefingInput input) {
        TeamMessage message = compose(input);
        return messenger.post(properties.channel(), message);
    }

    private TeamMessage compose(BriefingInput input) {
        Prospect prospect = input.prospect();
        List<Block> blocks = new ArrayList<>();

        String title = prospect != null ? prospect.getName() : "Unattributed call";
        blocks.add(new Header(title));
        blocks.add(new Context(headerContext(prospect)));

        CallAnalysis analysis = input.analysis();
        if (analysis != null && analysis.summary() != null && !analysis.summary().isBlank()) {
            blocks.add(new Section("*What's new*\n" + analysis.summary()));
        }

        String deltas = deltasSection(input.deltas());
        if (deltas != null) {
            blocks.add(new Section(deltas));
        }

        String research = researchSection(input.researchHighlights());
        if (research != null) {
            blocks.add(new Section(research));
        }

        String actionItems = actionItemsSection(analysis);
        if (actionItems != null) {
            blocks.add(new Section(actionItems));
        }

        String jira = jiraSection(input.backlog());
        if (jira != null) {
            blocks.add(new Section(jira));
        }

        String nextSteps = nextStepsSection(analysis, input.deltas());
        if (nextSteps != null) {
            blocks.add(new Section(nextSteps));
        }

        if (!input.skippedSteps().isEmpty()) {
            blocks.add(new Divider());
            blocks.add(new Section("*What could not be done*\n"
                    + bullets(input.skippedSteps().stream().map(s -> s + " step was skipped").toList())));
        }

        return new TeamMessage(fallback(title, prospect), blocks);
    }

    private String headerContext(Prospect prospect) {
        if (prospect == null) {
            return "No prospect resolved for this run";
        }
        return "Stage: %s  ·  Deal health: %s".formatted(
                orDash(prospect.getStage()), orDash(prospect.getDealHealth()));
    }

    private String deltasSection(Deltas deltas) {
        if (deltas == null) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        if (deltas.firstRun()) {
            lines.add("First call with this prospect.");
        }
        addAll(lines, "New: ", deltas.objectionsRaised());
        addAll(lines, "Resolved: ", deltas.objectionsResolved());
        addAll(lines, "New commitment: ", deltas.commitmentsNew());
        addAll(lines, "Carried commitment: ", deltas.commitmentsCarried());
        if (deltas.stageFrom() != null && deltas.stageTo() != null
                && !deltas.stageFrom().equals(deltas.stageTo())) {
            lines.add("Stage: " + deltas.stageFrom() + " → " + deltas.stageTo());
        }
        return lines.isEmpty() ? null : "*Since last time*\n" + bullets(lines);
    }

    private String researchSection(String highlights) {
        return highlights == null || highlights.isBlank() ? null : "*Research*\n" + highlights;
    }

    private String actionItemsSection(CallAnalysis analysis) {
        if (analysis == null || analysis.actionItems().isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (CallAnalysis.ActionItem item : analysis.actionItems()) {
            String due = item.dueHint() == null || item.dueHint().isBlank() ? "" : " (" + item.dueHint() + ")";
            lines.add(orDash(item.owner()) + ": " + orDash(item.task()) + due);
        }
        return "*Action items*\n" + bullets(lines);
    }

    private String jiraSection(BacklogResult backlog) {
        if (backlog == null || backlog.outcomes().isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (BacklogResult.TicketOutcome outcome : backlog.outcomes()) {
            String verb = switch (outcome.action()) {
                case CREATED -> "Created";
                case COMMENTED -> "Updated";
                case SKIPPED -> "Skipped";
            };
            String link = outcome.key() == null ? "" : link(outcome.key(), outcome.url());
            lines.add((link.isEmpty() ? verb : verb + " " + link) + " — " + outcome.feature());
        }
        return "*Backlog*\n" + bullets(lines);
    }

    private String nextStepsSection(CallAnalysis analysis, Deltas deltas) {
        List<String> lines = new ArrayList<>();
        if (deltas != null) {
            for (String raised : deltas.objectionsRaised()) {
                lines.add("Address objection — " + raised);
            }
        }
        if (analysis != null) {
            for (CallAnalysis.ActionItem item : analysis.actionItems()) {
                lines.add("Follow through: " + orDash(item.task()));
            }
        }
        return lines.isEmpty() ? null : "*Recommended next steps*\n" + bullets(lines);
    }

    private String fallback(String title, Prospect prospect) {
        return prospect == null ? "Briefing: " + title
                : "Briefing: %s (%s)".formatted(title, orDash(prospect.getStage()));
    }

    private void addAll(List<String> lines, String prefix, List<String> values) {
        for (String value : values) {
            lines.add(prefix + value);
        }
    }

    private String bullets(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append("• ").append(line).append('\n');
        }
        return sb.toString().stripTrailing();
    }

    private String link(String text, String url) {
        return url == null || url.isBlank() ? text : "[" + text + "](" + url + ")";
    }

    private String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
