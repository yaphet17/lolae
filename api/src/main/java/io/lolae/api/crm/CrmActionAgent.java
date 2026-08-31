package io.lolae.api.crm;

import io.lolae.api.ai.Agent;
import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.LanguageModel;
import io.lolae.api.crm.CrmActionRequest.Candidate;
import io.lolae.api.crm.CrmProvider.StageOption;
import io.lolae.api.prospect.domain.Deltas;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Decides which CRM actions a call justifies: whether to advance the record's lifecycle stage (and to which of
 * the allowed forward stages), and which rep-owned follow-ups to turn into tasks. Kept behind the typed
 * {@link Agent} contract so a model outage degrades to a safe deterministic fallback (no stage move, tasks
 * taken verbatim from the rep's action items) rather than a fabricated decision. Nothing here writes to the
 * CRM — the caller folds the draft into proposals the user approves.
 */
@Component
public class CrmActionAgent extends Agent<CrmActionRequest, CrmActionDraft> {

    private final LanguageModel languageModel;
    private final AiProperties ai;

    public CrmActionAgent(LanguageModel languageModel, AiProperties ai) {
        this.languageModel = languageModel;
        this.ai = ai;
    }

    @Override
    public String name() {
        return "crm-action";
    }

    @Override
    protected CrmActionDraft run(CrmActionRequest input) {
        List<CrmActionDraft.Task> fallbackTasks = input.candidateTasks().stream()
                .map(c -> new CrmActionDraft.Task(c.description(), null, c.dueHint(), "MEDIUM"))
                .toList();

        // Nothing to reason about: no forward stage available and no follow-ups to consider.
        if (input.allowedTargets().isEmpty() && input.candidateTasks().isEmpty()) {
            return new CrmActionDraft(null, List.of());
        }

        CrmActionDraft draft = languageModel.generate(ai.modelFor("crm"), prompt(input), CrmActionDraft.class);
        if (draft == null) {
            return new CrmActionDraft(null, fallbackTasks);
        }
        List<CrmActionDraft.Task> tasks = draft.tasks().isEmpty() && !input.candidateTasks().isEmpty()
                ? fallbackTasks : draft.tasks();
        return new CrmActionDraft(draft.lifecycleStage(), tasks);
    }

    private String prompt(CrmActionRequest input) {
        return """
                You keep a sales CRM record current after a call. Decide two things, conservatively.

                1) Lifecycle stage. The record is currently at "%s". You may ONLY move it forward to one of the
                   allowed stages below, and only when the call clearly justifies the advance (a real
                   commitment, a resolved blocker, a demo/opportunity created). If unsure, leave it unchanged.
                   Allowed forward stages (internal value — label):
                   %s

                2) Tasks. Turn the rep's own follow-ups below into tasks. Use ONLY these items — never invent
                   work. Give each a short imperative title, an optional one-line body, keep the timing hint,
                   and a priority of LOW, MEDIUM, or HIGH. Drop anything that is not a concrete follow-up.
                   Rep follow-ups:
                   %s

                Deal signals: health=%s. %s

                Return a JSON object: {"lifecycleStage": <internal value or null>,
                "tasks": [{"title": ..., "body": ..., "dueHint": ..., "priority": ...}]}.
                Use null for lifecycleStage when no advance is warranted, and [] when there are no tasks.
                """.formatted(
                orDash(input.currentStageLabel()),
                stagesText(input.allowedTargets()),
                candidatesText(input.candidateTasks()),
                input.dealHealth() == null ? "unknown" : input.dealHealth().name().toLowerCase(),
                deltasText(input.deltas()));
    }

    private String stagesText(List<StageOption> stages) {
        if (stages.isEmpty()) {
            return "(none — do not change the stage)";
        }
        return stages.stream()
                .map(s -> "- " + s.value() + " — " + s.label())
                .collect(Collectors.joining("\n                   "));
    }

    private String candidatesText(List<Candidate> candidates) {
        if (candidates.isEmpty()) {
            return "(none — return an empty task list)";
        }
        return candidates.stream()
                .map(c -> "- " + c.description() + (c.dueHint() == null || c.dueHint().isBlank()
                        ? "" : " (due: " + c.dueHint() + ")"))
                .collect(Collectors.joining("\n                   "));
    }

    private String deltasText(Deltas deltas) {
        if (deltas == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        if (deltas.stageFrom() != null && deltas.stageTo() != null
                && !deltas.stageFrom().equals(deltas.stageTo())) {
            text.append("Our deal stage moved ").append(deltas.stageFrom()).append(" -> ")
                    .append(deltas.stageTo()).append(". ");
        }
        if (deltas.commitmentsNew() != null && !deltas.commitmentsNew().isEmpty()) {
            text.append("New commitments: ").append(String.join("; ", deltas.commitmentsNew())).append(". ");
        }
        if (deltas.objectionsResolved() != null && !deltas.objectionsResolved().isEmpty()) {
            text.append("Resolved objections: ").append(String.join("; ", deltas.objectionsResolved())).append(".");
        }
        return text.toString();
    }

    private String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
