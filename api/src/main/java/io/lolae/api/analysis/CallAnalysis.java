package io.lolae.api.analysis;

import java.util.List;

/**
 * The Analyst's (A1) typed contract (FR-2.1): a structured reading of one transcript. Every extracted
 * item carries a verbatim {@code quote} from the transcript (FR-2.2) — the schema is the enforcement
 * point, and downstream (Jira bodies, briefings) relies on it. {@code prospectName} is the company the
 * call is with; Phase 2 resolves the durable {@code Prospect} from it (Meet attendee resolution is
 * Phase 6). Null collections are normalized to empty so callers never null-check.
 */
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

    /** A person on the call and which side they represent. */
    public record Participant(String name, String role, Party side) {
    }

    /** An explicit customer pain point with its supporting quote (FR-2.2). */
    public record PainPoint(String description, String quote) {
    }

    /** A feature request/signal: the ask, our interpretation, and the verbatim quote (FR-2.1, FR-2.2). */
    public record FeatureRequest(String request, String interpretation, String quote) {
    }

    /** An objection with its type and supporting quote (FR-2.1, FR-2.2). */
    public record Objection(ObjectionType type, String description, String quote) {
    }

    /** A commitment made by either side, with a due hint and supporting quote (FR-2.1, FR-2.2). */
    public record Commitment(Party party, String text, String dueHint, String quote) {
    }

    /** An action item: owner, task, due hint, supporting quote (FR-2.1, FR-2.2). */
    public record ActionItem(String owner, String task, String dueHint, String quote) {
    }
}
