package io.lolae.api.prospect;

import java.util.UUID;

/**
 * A cumulative feature interest (FR-4.1), stored in the prospect's feature_interests JSONB. Carries the
 * verbatim quote (FR-2.2) and the run it was first seen in (audit trail, FR-4.4).
 */
public record FeatureInterest(String label, String quote, UUID firstSeenRun) {
}
