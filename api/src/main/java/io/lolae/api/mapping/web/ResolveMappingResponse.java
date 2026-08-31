package io.lolae.api.mapping.web;

import io.lolae.api.run.domain.RunStatus;

import java.util.UUID;

public record ResolveMappingResponse(UUID runId, UUID prospectId, RunStatus status) {
}
