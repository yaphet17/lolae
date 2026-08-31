package io.lolae.api.crm;

import io.lolae.api.ai.Agent;
import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.LanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.prospect.domain.Deltas;
import io.lolae.api.prospect.domain.Prospect;
import org.springframework.stereotype.Component;

/**
 * Produces the "Lolae Summary" to propose for a CRM contact/company. With no existing summary it composes
 * one deterministically from the call; with an existing summary it asks the model to fold the latest call
 * into it (FR: "if summary exists, analyze it and update with latest info"). Kept behind the typed
 * {@link Agent} contract so a model outage is a skipped step, never a fabricated summary.
 */
@Component
public class CrmSummaryAgent extends Agent<CrmSummaryRequest, CrmSummaryDraft> {

    private final LanguageModel languageModel;
    private final AiProperties ai;

    public CrmSummaryAgent(LanguageModel languageModel, AiProperties ai) {
        this.languageModel = languageModel;
        this.ai = ai;
    }

    @Override
    public String name() {
        return "crm-summary";
    }

    @Override
    protected CrmSummaryDraft run(CrmSummaryRequest input) {
        String existing = input.existingSummary();
        if (existing == null || existing.isBlank()) {
            return new CrmSummaryDraft(compose(input));
        }
        CrmSummaryDraft draft = languageModel.generate(ai.modelFor("crm"), mergePrompt(input, existing),
                CrmSummaryDraft.class);
        if (draft == null || draft.summary() == null || draft.summary().isBlank()) {
            // Model returned nothing usable — keep the existing summary and append this call deterministically.
            return new CrmSummaryDraft(existing.strip() + "\n\n" + compose(input));
        }
        return draft;
    }

    private String compose(CrmSummaryRequest input) {
        CallAnalysis analysis = input.analysis();
        Prospect prospect = input.prospect();
        StringBuilder text = new StringBuilder();
        if (analysis != null && analysis.summary() != null && !analysis.summary().isBlank()) {
            text.append(analysis.summary().strip());
        }
        String stage = prospect == null ? null : prospect.getStage();
        String health = prospect == null ? null : prospect.getDealHealth();
        if (stage != null || health != null) {
            if (text.length() > 0) {
                text.append("\n\n");
            }
            text.append("Deal stage: ").append(orUnknown(stage))
                    .append(". Deal health: ").append(orUnknown(health)).append('.');
        }
        return text.length() == 0 ? "Discussed on a recent call." : text.toString();
    }

    private String mergePrompt(CrmSummaryRequest input, String existing) {
        CallAnalysis analysis = input.analysis();
        Deltas deltas = input.deltas();
        return """
                You maintain a concise CRM summary for a sales contact. Update the existing summary by folding
                in what is new from the latest call. Keep it to 3-5 sentences, factual, no invented details,
                and drop anything the latest call makes stale. Return only the updated summary text.

                Existing CRM summary:
                %s

                Latest call summary:
                %s

                What changed since last time:
                %s

                Return a JSON object with a single field "summary".
                """.formatted(
                existing.strip(),
                analysis == null ? "—" : orDash(analysis.summary()),
                deltasText(deltas));
    }

    private String deltasText(Deltas deltas) {
        if (deltas == null) {
            return "—";
        }
        StringBuilder text = new StringBuilder();
        append(text, "New objections", deltas.objectionsRaised());
        append(text, "Resolved objections", deltas.objectionsResolved());
        append(text, "New commitments", deltas.commitmentsNew());
        if (deltas.stageFrom() != null && deltas.stageTo() != null
                && !deltas.stageFrom().equals(deltas.stageTo())) {
            text.append("Stage: ").append(deltas.stageFrom()).append(" -> ").append(deltas.stageTo()).append('\n');
        }
        return text.length() == 0 ? "—" : text.toString();
    }

    private void append(StringBuilder text, String label, java.util.List<String> values) {
        if (values != null && !values.isEmpty()) {
            text.append(label).append(": ").append(String.join("; ", values)).append('\n');
        }
    }

    private String orUnknown(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }

    private String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
