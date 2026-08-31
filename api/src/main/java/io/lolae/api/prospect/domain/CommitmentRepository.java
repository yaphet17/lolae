package io.lolae.api.prospect.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CommitmentRepository extends JpaRepository<Commitment, UUID> {

    List<Commitment> findByProspectId(UUID prospectId);

    List<Commitment> findByProspectIdAndStatus(UUID prospectId, CommitmentStatus status);

    @Query("SELECT DISTINCT c.prospectId FROM Commitment c WHERE c.status = ?1")
    List<UUID> findDistinctProspectIdsByStatus(CommitmentStatus status);

    @Query("SELECT DISTINCT c.prospectId FROM Commitment c, Prospect p "
            + "WHERE p.id = c.prospectId AND p.accountId = ?1 AND c.status = ?2")
    List<UUID> findDistinctProspectIdsByAccountAndStatus(UUID accountId, CommitmentStatus status);
}
