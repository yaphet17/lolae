package io.lolae.api.prospect.web;

import io.lolae.api.prospect.domain.Commitment;
import io.lolae.api.prospect.domain.CommitmentStatus;
import io.lolae.api.prospect.domain.Contact;
import io.lolae.api.prospect.domain.FeatureInterest;
import io.lolae.api.prospect.domain.Objection;
import io.lolae.api.prospect.domain.ObjectionStatus;
import io.lolae.api.prospect.domain.Prospect;

import io.lolae.api.run.web.RunSummary;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProspectDetail(
        UUID id,
        String name,
        String slug,
        String stage,
        String dealHealth,
        UUID ownerUserId,
        String ownerName,
        String researchHighlights,
        List<String> researchSources,
        List<String> topics,
        List<ContactView> contacts,
        List<FeatureInterestView> featureInterests,
        List<ObjectionView> objections,
        List<CommitmentView> commitments,
        List<RunSummary> runs,
        Instant createdAt,
        Instant updatedAt
) {

    public static ProspectDetail of(Prospect prospect, String ownerName, List<Objection> objections,
                                    List<Commitment> commitments, List<RunSummary> runs) {
        Object highlights = prospect.getFirmographics() == null ? null
                : prospect.getFirmographics().get("researchHighlights");
        return new ProspectDetail(
                prospect.getId(),
                prospect.getName(),
                prospect.getSlug(),
                prospect.getStage(),
                prospect.getDealHealth(),
                prospect.getCreatedByUserId(),
                ownerName,
                highlights == null ? null : highlights.toString(),
                List.copyOf(prospect.getResearchSources()),
                List.copyOf(prospect.getTopics()),
                prospect.getContacts().stream().map(ContactView::from).toList(),
                prospect.getFeatureInterests().stream().map(FeatureInterestView::from).toList(),
                objections.stream().map(ObjectionView::from).toList(),
                commitments.stream().map(CommitmentView::from).toList(),
                runs,
                prospect.getCreatedAt(),
                prospect.getUpdatedAt());
    }

    public record ContactView(String name, String role) {
        static ContactView from(Contact contact) {
            return new ContactView(contact.name(), contact.role());
        }
    }

    public record FeatureInterestView(String label, String quote) {
        static FeatureInterestView from(FeatureInterest interest) {
            return new FeatureInterestView(interest.label(), interest.quote());
        }
    }

    public record ObjectionView(String type, String quote, ObjectionStatus status) {
        static ObjectionView from(Objection objection) {
            return new ObjectionView(objection.getType().name(), objection.getQuote(), objection.getStatus());
        }
    }

    public record CommitmentView(String madeBy, String text, String dueHint, CommitmentStatus status) {
        static CommitmentView from(Commitment commitment) {
            return new CommitmentView(commitment.getMadeBy().name(), commitment.getText(),
                    commitment.getDueHint(), commitment.getStatus());
        }
    }
}
