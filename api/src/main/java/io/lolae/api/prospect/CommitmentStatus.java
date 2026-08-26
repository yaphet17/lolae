package io.lolae.api.prospect;

/** Lifecycle of a commitment in the ledger (FR-4.1). Kept/broken detection is refined in later phases. */
public enum CommitmentStatus {
    OPEN,
    KEPT,
    BROKEN
}
