package io.lolae.api.run;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RunRepository extends JpaRepository<Run, UUID> {

    // Transcript-hash dedup (FR-1.6) is scoped to the tenant so two customers ingesting the same transcript
    // get separate runs; the tenant-less machine webhook dedups within the null-tenant space.
    Optional<Run> findByTenantIdAndTranscriptHash(String tenantId, String transcriptHash);

    Optional<Run> findByTranscriptHashAndTenantIdIsNull(String transcriptHash);

    Optional<Run> findByMeetConferenceId(String meetConferenceId);

    @EntityGraph(attributePaths = "actions")
    Optional<Run> findWithActionsById(UUID id);

    List<Run> findByStatusAndTenantIdOrderByCreatedAtAsc(RunStatus status, String tenantId);

    List<Run> findByOrderByCreatedAtDesc(Limit limit);

    List<Run> findByProspectIdOrderByCreatedAtDesc(UUID prospectId, Limit limit);
}
