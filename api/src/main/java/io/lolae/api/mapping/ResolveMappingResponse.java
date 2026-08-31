package io.lolae.api.mapping;

import io.lolae.api.run.RunStatus;

import java.util.UUID;

public record ResolveMappingResponse(UUID runId, UUID prospectId, RunStatus status) {
}
