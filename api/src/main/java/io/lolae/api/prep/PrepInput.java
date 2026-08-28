package io.lolae.api.prep;

import io.lolae.api.prospect.Commitment;
import io.lolae.api.prospect.Objection;
import io.lolae.api.prospect.Prospect;

import java.util.List;

/**
 * Input to the Prep agent (A6) for one prospect: the profile plus its open items — unresolved objections
 * and open commitments (the commitments-ledger view, US-4) — from which the deterministic prep brief is
 * composed (FR-6.2).
 */
public record PrepInput(Prospect prospect, List<Objection> openObjections, List<Commitment> openCommitments) {

    public PrepInput {
        openObjections = openObjections == null ? List.of() : List.copyOf(openObjections);
        openCommitments = openCommitments == null ? List.of() : List.copyOf(openCommitments);
    }
}
