package io.lolae.api.run;

/** Outcome of a ledger entry. SKIPPED records skip-and-log (NFR-3) without failing the run. */
public enum ActionStatus {
    SUCCEEDED,
    SKIPPED,
    FAILED
}
