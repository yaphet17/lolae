package io.lolae.api.run.domain;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RunRepository extends JpaRepository<Run, UUID> {

    Optional<Run> findByAccountIdAndTranscriptHash(UUID accountId, String transcriptHash);

    Optional<Run> findByTranscriptHashAndAccountIdIsNull(String transcriptHash);

    Optional<Run> findByMeetConferenceId(String meetConferenceId);

    @EntityGraph(attributePaths = "actions")
    Optional<Run> findWithActionsById(UUID id);

    @EntityGraph(attributePaths = "actions")
    Optional<Run> findWithActionsByIdAndAccountId(UUID id, UUID accountId);

    List<Run> findByStatusAndAccountIdOrderByCreatedAtAsc(RunStatus status, UUID accountId);

    List<Run> findByAccountIdOrderByCreatedAtDesc(UUID accountId, Limit limit);

    List<Run> findByAccountIdAndProspectIdOrderByCreatedAtDesc(UUID accountId, UUID prospectId, Limit limit);
}
