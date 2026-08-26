package io.lolae.api.prospect;

import java.util.UUID;

/** Outcome of applying one call to a prospect's memory: the resolved prospect and the computed deltas. */
public record MemoryResult(UUID prospectId, Deltas deltas) {
}
