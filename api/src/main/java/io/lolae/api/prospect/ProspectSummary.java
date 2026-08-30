package io.lolae.api.prospect;

import java.time.Instant;
import java.util.UUID;

/**
 * Compact prospect row for the list / autocomplete (FR-7). {@code ownerUserId} / {@code ownerName}
 * identify the account member who created the prospect, so members see whose it is.
 */
public record ProspectSummary(
        UUID id,
        String name,
        String slug,
        String stage,
        String dealHealth,
        UUID ownerUserId,
        String ownerName,
        Instant updatedAt
) {

    public static ProspectSummary from(Prospect prospect, String ownerName) {
        return new ProspectSummary(prospect.getId(), prospect.getName(), prospect.getSlug(),
                prospect.getStage(), prospect.getDealHealth(), prospect.getCreatedByUserId(), ownerName,
                prospect.getUpdatedAt());
    }
}
