package io.lolae.api.crm.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CrmProposalRepository extends JpaRepository<CrmProposal, UUID> {

    Optional<CrmProposal> findByRunId(UUID runId);

    Optional<CrmProposal> findByIdAndAccountId(UUID id, UUID accountId);

    List<CrmProposal> findByAccountIdAndStatusOrderByCreatedAtAsc(UUID accountId, CrmProposalStatus status);
}
