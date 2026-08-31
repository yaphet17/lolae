package io.lolae.api.prospect.web;

import io.lolae.api.prospect.domain.Prospect;

import java.time.Instant;
import java.util.UUID;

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
