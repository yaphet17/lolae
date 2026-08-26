package io.lolae.api.analysis;

import io.lolae.api.ai.Agent;
import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.LanguageModel;
import org.springframework.stereotype.Component;

/**
 * A1 — the Analyst. Reads one transcript and returns a structured {@link CallAnalysis} (FR-2) via the
 * {@link LanguageModel} port; every extracted item must carry a verbatim quote (FR-2.2), which the
 * prompt demands and the typed schema shapes. Which model serves the Analyst is configuration
 * ({@code lolae.ai.agents.analyst.model}), so it can be swapped without touching this class.
 */
@Component
public class Analyst extends Agent<String, CallAnalysis> {

    private final LanguageModel languageModel;
    private final AiProperties ai;

    public Analyst(LanguageModel languageModel, AiProperties ai) {
        this.languageModel = languageModel;
        this.ai = ai;
    }

    @Override
    public String name() {
        return "analyst";
    }

    @Override
    protected CallAnalysis run(String transcript) {
        return languageModel.generate(ai.modelFor("analyst"), prompt(transcript), CallAnalysis.class);
    }

    private String prompt(String transcript) {
        return """
                You are a sales-call analyst. Read the transcript and produce a structured CallAnalysis.

                Rules:
                - prospectName is the customer company the call is with (not the seller).
                - callType is one of DISCOVERY, DEMO, NEGOTIATION, FOLLOW_UP (infer it).
                - Classify each objection as PRICING, SECURITY, INTEGRATION, TIMING, or OTHER.
                - party is PROSPECT for the customer side and US for the selling side.
                - dealHealth is one of STRONG, PROMISING, AT_RISK, STALLED.
                - EVERY pain point, feature request, objection, commitment, and action item MUST include a
                  short verbatim `quote` copied exactly from the transcript. Never invent a quote.
                - Extract only what the transcript supports; omit anything you cannot ground in a quote.

                Transcript:
                %s
                """.formatted(transcript);
    }
}
