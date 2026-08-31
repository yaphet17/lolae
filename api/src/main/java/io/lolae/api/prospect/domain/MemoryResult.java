package io.lolae.api.prospect.domain;

import java.util.UUID;

public record MemoryResult(UUID prospectId, Deltas deltas) {
}
