package io.lolae.api.briefing;

import io.lolae.api.ai.Agent;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.backlog.BacklogResult;
import io.lolae.api.messaging.TeamMessage.Block;
import io.lolae.api.messaging.TeamMessage.Context;
import io.lolae.api.messaging.TeamMessage.Divider;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.prospect.domain.Deltas;
import io.lolae.api.prospect.domain.Prospect;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static io.lolae.api.messaging.Markdown.bullets;
import static io.lolae.api.messaging.Markdown.healthDot;
import static io.lolae.api.messaging.Markdown.link;
import static io.lolae.api.messaging.Markdown.orDash;

@Component
public class Briefing extends Agent<BriefingInput, MessageRef> {

    private final TeamMessengers messengers;
    private final BriefingProperties properties;

    public Briefing(TeamMessengers messengers, BriefingProperties properties) {
        this.messengers = messengers;
        this.properties = properties;
    }

    @Override
    public String name() {
        return "briefing";
    }

    @Override
    protected MessageRef run(BriefingInput input) {
        TeamMessage message = compose(input);
        return messengers.forAccount(input.accountId()).post(properties.channel(), message);
    }

    private TeamMessage compose(BriefingInput input) {
        Prospect prospect = input.prospect();
        List<Block> blocks = new ArrayList<>();

        String title = prospect != null ? prospect.getName() : "Unattributed call";
        blocks.add(new Header(title));
        blocks.add(new Context(headerContext(prospect)));

        CallAnalysis analysis = input.analysis();
        boolean hasSummary = analysis != null && analysis.summary() != null && !analysis.summary().isBlank();
        if (hasSummary) {
            blocks.add(new Divider());
            blocks.add(new Section("✨ *What's new*\n" + analysis.summary()));
        }

        List<Block> body = new ArrayList<>();
        addSection(body, deltasSection(input.deltas()));
        addSection(body, researchSection(input.researchHighlights()));
        addSection(body, crmSection(input.crm()));
        addSection(body, actionItemsSection(analysis));
        addSection(body, jiraSection(input.backlog()));
        if (!body.isEmpty()) {
            blocks.add(new Divider());
            blocks.addAll(body);
        }

        String nextSteps = nextStepsSection(analysis, input.deltas());
        if (nextSteps != null) {
            blocks.add(new Divider());
            blocks.add(new Section(nextSteps));
        }

        if (!input.skippedSteps().isEmpty()) {
            blocks.add(new Divider());
            blocks.add(new Section("⚠️ *What could not be done*\n"
                    + bullets(input.skippedSteps().stream().map(s -> s + " step was skipped").toList())));
        }

        return new TeamMessage(fallback(title, prospect), blocks);
    }

    private void addSection(List<Block> blocks, String markdown) {
        if (markdown != null) {
            blocks.add(new Section(markdown));
        }
    }

    private String headerContext(Prospect prospect) {
        if (prospect == null) {
            return "No prospect resolved for this run";
        }
        return "📍 Stage: *%s*   ·   %s Deal health: *%s*".formatted(
                orDash(prospect.getStage()), healthDot(prospect.getDealHealth()), orDash(prospect.getDealHealth()));
    }

    private String deltasSection(Deltas deltas) {
        if (deltas == null) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        if (deltas.firstRun()) {
            lines.add("🌱 First call with this prospect.");
        }
        addAll(lines, "⚠️ ", deltas.objectionsRaised());
        addAll(lines, "✅ Resolved — ", deltas.objectionsResolved());
        addAll(lines, "🤝 New commitment — ", deltas.commitmentsNew());
        addAll(lines, "↪️ Carried — ", deltas.commitmentsCarried());
        if (deltas.stageFrom() != null && deltas.stageTo() != null
                && !deltas.stageFrom().equals(deltas.stageTo())) {
            lines.add("📈 Stage: " + deltas.stageFrom() + " → " + deltas.stageTo());
        }
        return lines.isEmpty() ? null : "🔄 *Since last time*\n" + bullets(lines);
    }

    private String researchSection(String highlights) {
        return highlights == null || highlights.isBlank() ? null : "🔍 *Research*\n" + highlights;
    }

    private String crmSection(io.lolae.api.crm.CrmContext crm) {
        if (crm == null || crm.isEmpty()) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        if (crm.contactName() != null && !crm.contactName().isBlank()) {
            parts.add(crm.jobTitle() == null || crm.jobTitle().isBlank()
                    ? crm.contactName() : crm.contactName() + " — " + crm.jobTitle());
        }
        if (crm.companyName() != null && !crm.companyName().isBlank()) {
            parts.add(crm.companyName());
        }
        return parts.isEmpty() ? null : "👤 *CRM*\n" + String.join(" · ", parts);
    }

    private String actionItemsSection(CallAnalysis analysis) {
        if (analysis == null || analysis.actionItems().isEmpty()) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (CallAnalysis.ActionItem item : analysis.actionItems()) {
            String due = item.dueHint() == null || item.dueHint().isBlank() ? "" : "  _(" + item.dueHint() + ")_";
            lines.add("*" + orDash(item.owner()) + "* — " + orDash(item.task()) + due);
        }
        return "✅ *Action items*\n" + bullets(lines);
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
        return "📋 *Backlog*\n" + bullets(lines);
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
        return lines.isEmpty() ? null : "🚀 *Recommended next steps*\n" + bullets(lines);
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
}
