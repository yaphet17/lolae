package io.lolae.api.prospect;

import io.lolae.api.ai.Agent;
import org.springframework.stereotype.Component;

/**
 * A3 — the Memory agent. Deterministic Java (no model call): it resolves the prospect, computes deltas
 * versus the prior profile, and merges the new call in (FR-4). Kept behind the {@link Agent} base for
 * the same tracing hooks as the model-backed agents; the actual memory logic lives in
 * {@link ProspectService}.
 */
@Component
public class MemoryAgent extends Agent<MemoryInput, MemoryResult> {

    private final ProspectService prospects;

    public MemoryAgent(ProspectService prospects) {
        this.prospects = prospects;
    }

    @Override
    public String name() {
        return "memory";
    }

    @Override
    protected MemoryResult run(MemoryInput input) {
        return prospects.applyCall(input.analysis(), input.runId(), input.occurredAt(),
                input.boundProspectId(), input.accountId(), input.createdByUserId());
    }
}
