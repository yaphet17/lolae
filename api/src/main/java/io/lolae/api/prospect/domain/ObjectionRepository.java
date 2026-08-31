package io.lolae.api.prospect.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface ObjectionRepository extends JpaRepository<Objection, UUID> {

    List<Objection> findByProspectId(UUID prospectId);

    List<Objection> findByProspectIdAndStatus(UUID prospectId, ObjectionStatus status);

    @Query("SELECT DISTINCT o.prospectId FROM Objection o WHERE o.status = ?1")
    List<UUID> findDistinctProspectIdsByStatus(ObjectionStatus status);

    @Query("SELECT DISTINCT o.prospectId FROM Objection o, Prospect p "
            + "WHERE p.id = o.prospectId AND p.accountId = ?1 AND o.status = ?2")
    List<UUID> findDistinctProspectIdsByAccountAndStatus(UUID accountId, ObjectionStatus status);
}
