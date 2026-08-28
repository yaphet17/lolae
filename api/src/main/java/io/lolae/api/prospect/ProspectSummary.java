package io.lolae.api.prospect;

import java.time.Instant;
import java.util.UUID;

/** Compact prospect row for the list / autocomplete (FR-7). */
public record ProspectSummary(
        UUID id,
        String name,
        String slug,
        String stage,
        String dealHealth,
        Instant updatedAt
) {

    public static ProspectSummary from(Prospect prospect) {
        return new ProspectSummary(prospect.getId(), prospect.getName(), prospect.getSlug(),
                prospect.getStage(), prospect.getDealHealth(), prospect.getUpdatedAt());
    }
}
