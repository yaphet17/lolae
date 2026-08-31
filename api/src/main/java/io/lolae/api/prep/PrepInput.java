package io.lolae.api.prep;

import io.lolae.api.prospect.Commitment;
import io.lolae.api.prospect.Objection;
import io.lolae.api.prospect.Prospect;

import java.util.List;

public record PrepInput(Prospect prospect, List<Objection> openObjections, List<Commitment> openCommitments) {

    public PrepInput {
        openObjections = openObjections == null ? List.of() : List.copyOf(openObjections);
        openCommitments = openCommitments == null ? List.of() : List.copyOf(openCommitments);
    }
}
