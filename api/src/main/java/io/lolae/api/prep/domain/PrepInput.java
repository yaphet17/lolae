package io.lolae.api.prep.domain;

import io.lolae.api.prospect.domain.Commitment;
import io.lolae.api.prospect.domain.Objection;
import io.lolae.api.prospect.domain.Prospect;

import java.util.List;

public record PrepInput(Prospect prospect, List<Objection> openObjections, List<Commitment> openCommitments) {

    public PrepInput {
        openObjections = openObjections == null ? List.of() : List.copyOf(openObjections);
        openCommitments = openCommitments == null ? List.of() : List.copyOf(openCommitments);
    }
}
