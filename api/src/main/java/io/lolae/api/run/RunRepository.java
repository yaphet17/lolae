package io.lolae.api.run;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RunRepository extends JpaRepository<Run, UUID> {

    // Transcript-hash dedup (FR-1.6) is scoped to the account so two customers ingesting the same
    // transcript get separate runs; the account-less machine webhook dedups within the null-account space.
    Optional<Run> findByAccountIdAndTranscriptHash(UUID accountId, String transcriptHash);

    Optional<Run> findByTranscriptHashAndAccountIdIsNull(String transcriptHash);

    Optional<Run> findByMeetConferenceId(String meetConferenceId);

    @EntityGraph(attributePaths = "actions")
    Optional<Run> findWithActionsById(UUID id);

    /** Account-scoped run detail (with its ledger); empty across accounts so ids can't be probed. */
    @EntityGraph(attributePaths = "actions")
    Optional<Run> findWithActionsByIdAndAccountId(UUID id, UUID accountId);

    List<Run> findByStatusAndAccountIdOrderByCreatedAtAsc(RunStatus status, UUID accountId);

    List<Run> findByAccountIdOrderByCreatedAtDesc(UUID accountId, Limit limit);

    List<Run> findByAccountIdAndProspectIdOrderByCreatedAtDesc(UUID accountId, UUID prospectId, Limit limit);
}
