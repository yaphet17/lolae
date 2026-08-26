package io.lolae.api.prospect;

import io.lolae.api.analysis.CallAnalysis;

import java.time.Instant;
import java.util.UUID;

/** Input to the Memory agent (A3): the run's analysis, the run id (audit trail), and when it occurred. */
public record MemoryInput(CallAnalysis analysis, UUID runId, Instant occurredAt) {
}
