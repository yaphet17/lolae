package io.lolae.api.prospect;

import java.util.UUID;

public record FeatureInterest(String label, String quote, UUID firstSeenRun) {
}
