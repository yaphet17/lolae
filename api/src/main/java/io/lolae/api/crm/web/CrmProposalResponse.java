package io.lolae.api.crm.web;

import io.lolae.api.crm.domain.CrmProposal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CrmProposalResponse(
        UUID id,
        UUID runId,
        UUID prospectId,
        String objectType,
        String resolvedObjectLabel,
        String contactEmail,
        String matchedBy,
        String status,
        List<CrmChangeView> changes,
        Instant createdAt
) {

    public static CrmProposalResponse from(CrmProposal proposal) {
        return new CrmProposalResponse(
                proposal.getId(),
                proposal.getRunId(),
                proposal.getProspectId(),
                proposal.getObjectType().name(),
                proposal.getResolvedObjectLabel(),
                proposal.getContactEmail(),
                proposal.getMatchedBy().name(),
                proposal.getStatus().name(),
                proposal.getChanges().stream().map(CrmChangeView::from).toList(),
                proposal.getCreatedAt());
    }
}
