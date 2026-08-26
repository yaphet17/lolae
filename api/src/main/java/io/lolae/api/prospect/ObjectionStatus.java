package io.lolae.api.prospect;

/** Lifecycle of a tracked objection (FR-4.1): open until a later call stops raising it (then resolved). */
public enum ObjectionStatus {
    OPEN,
    RESOLVED
}
