package io.lolae.api.prospect.domain;

import java.util.UUID;

public record FeatureInterest(String label, String quote, UUID firstSeenRun) {
}
