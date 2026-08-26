package io.lolae.api.prospect;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ObjectionRepository extends JpaRepository<Objection, UUID> {

    List<Objection> findByProspectId(UUID prospectId);

    List<Objection> findByProspectIdAndStatus(UUID prospectId, ObjectionStatus status);
}
