package io.lolae.api.prospect.domain;

import io.lolae.api.analysis.CallAnalysis;

import java.time.Instant;
import java.util.UUID;

public record MemoryInput(CallAnalysis analysis, UUID runId, Instant occurredAt, UUID boundProspectId,
                          UUID accountId, UUID createdByUserId) {
}
