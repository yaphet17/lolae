package io.lolae.api.prospect.service;

import io.lolae.api.prospect.domain.MemoryInput;
import io.lolae.api.prospect.domain.MemoryResult;

import io.lolae.api.ai.Agent;
import org.springframework.stereotype.Component;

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
