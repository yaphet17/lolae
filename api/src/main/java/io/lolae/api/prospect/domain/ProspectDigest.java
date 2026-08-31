package io.lolae.api.prospect.domain;

import java.util.List;

/**
 * A bounded view of a prospect's accumulated memory for feeding into an agent prompt: the most recent
 * topics and feature interests, capped, alongside the untruncated totals so a reader can say "N of M".
 * Storage keeps the full history — only what an agent sees is bounded. Recency is list order: topics and
 * feature interests are appended as calls arrive, so the tail is the newest.
 */
public record ProspectDigest(List<String> topics, int topicsTotal,
                             List<FeatureInterest> featureInterests, int featureInterestsTotal) {

    public static ProspectDigest of(Prospect prospect, int maxTopics, int maxFeatureInterests) {
        return new ProspectDigest(
                tail(prospect.getTopics(), maxTopics), prospect.getTopics().size(),
                tail(prospect.getFeatureInterests(), maxFeatureInterests), prospect.getFeatureInterests().size());
    }

    public boolean topicsTruncated() {
        return topicsTotal > topics.size();
    }

    private static <T> List<T> tail(List<T> all, int max) {
        if (max <= 0 || all.isEmpty()) {
            return List.of();
        }
        return all.size() <= max ? List.copyOf(all) : List.copyOf(all.subList(all.size() - max, all.size()));
    }
}
