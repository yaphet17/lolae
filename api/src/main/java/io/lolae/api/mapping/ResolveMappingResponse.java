package io.lolae.api.mapping;

import io.lolae.api.run.RunStatus;

import java.util.UUID;

/** The outcome of resolving a pending-mapping: the run is bound to the prospect and back in the pipeline. */
public record ResolveMappingResponse(UUID runId, UUID prospectId, RunStatus status) {
}
