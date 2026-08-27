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

                Respond with a SINGLE JSON object using EXACTLY these keys and value types — do not rename,
                nest, or omit keys, and do not add others:

                {
                  "prospectName": "customer company the call is with (not the seller)",
                  "callType": "DISCOVERY | DEMO | NEGOTIATION | FOLLOW_UP",
                  "participants": [{"name": "string", "role": "string", "side": "PROSPECT | US"}],
                  "topics": ["string"],
                  "painPoints": [{"description": "string", "quote": "verbatim transcript text"}],
                  "featureRequests": [{"request": "short label", "interpretation": "what they mean", "quote": "verbatim transcript text"}],
                  "objections": [{"type": "PRICING | SECURITY | INTEGRATION | TIMING | OTHER", "description": "string", "quote": "verbatim transcript text"}],
                  "commitments": [{"party": "PROSPECT | US", "text": "what was committed", "dueHint": "when, or null", "quote": "verbatim transcript text"}],
                  "actionItems": [{"owner": "who", "task": "what", "dueHint": "when, or null", "quote": "verbatim transcript text"}],
                  "dealHealth": "STRONG | PROMISING | AT_RISK | STALLED",
                  "summary": "one or two sentences"
                }

                Rules:
                - Use these exact field names; every list item MUST include all of its keys.
                - Every painPoint, featureRequest, objection, commitment, and actionItem MUST carry a short
                  verbatim `quote` copied exactly from the transcript. Never invent a quote.
                - When the customer asks for or requires a specific capability, integration, or feature
                  (e.g. "we need SSO", "must integrate with Okta", "need audit-log export") — even if raised
                  as a blocking requirement — capture it in `featureRequests`. If it also blocks the deal,
                  additionally record it as an `objection`.
                - Extract only what the transcript supports; use an empty list for a category with nothing to report.

                Transcript:
                %s
                """.formatted(transcript);
    }
}
