package io.lolae.api.prospect;

import java.util.UUID;

public record MemoryResult(UUID prospectId, Deltas deltas) {
}
