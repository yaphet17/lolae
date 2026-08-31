package io.lolae.api.analysis;

import java.util.List;

public record CallAnalysis(
        String prospectName,
        CallType callType,
        List<Participant> participants,
        List<String> topics,
        List<PainPoint> painPoints,
        List<FeatureRequest> featureRequests,
        List<Objection> objections,
        List<Commitment> commitments,
        List<ActionItem> actionItems,
        DealHealth dealHealth,
        String summary
) {

    public CallAnalysis {
        participants = participants == null ? List.of() : List.copyOf(participants);
        topics = topics == null ? List.of() : List.copyOf(topics);
        painPoints = painPoints == null ? List.of() : List.copyOf(painPoints);
        featureRequests = featureRequests == null ? List.of() : List.copyOf(featureRequests);
        objections = objections == null ? List.of() : List.copyOf(objections);
        commitments = commitments == null ? List.of() : List.copyOf(commitments);
        actionItems = actionItems == null ? List.of() : List.copyOf(actionItems);
    }

    public record Participant(String name, String role, Party side) {
    }

    public record PainPoint(String description, String quote) {
    }

    public record FeatureRequest(String request, String interpretation, String quote) {
    }

    public record Objection(ObjectionType type, String description, String quote) {
    }

    public record Commitment(Party party, String text, String dueHint, String quote) {
    }

    public record ActionItem(String owner, String task, String dueHint, String quote) {
    }
}
