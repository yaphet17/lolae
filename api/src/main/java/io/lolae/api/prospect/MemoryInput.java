package io.lolae.api.prospect;

import io.lolae.api.analysis.CallAnalysis;

import java.time.Instant;
import java.util.UUID;

/**
 * Input to the Memory agent (A3): the run's analysis, the run id (audit trail), and when it occurred.
 * {@code boundProspectId} is set when the prospect was already resolved before the pipeline ran — a Meet
 * call matched to a prospect by attendee domain, or a pending-mapping the user resolved (FR-1.7). When it
 * is null the Memory agent resolves the prospect from the analysis by name, scoped to {@code accountId} so
 * one account's call never merges onto another's prospect. {@code createdByUserId} stamps a newly created
 * prospect with the run's owner.
 */
public record MemoryInput(CallAnalysis analysis, UUID runId, Instant occurredAt, UUID boundProspectId,
                          UUID accountId, UUID createdByUserId) {
}
