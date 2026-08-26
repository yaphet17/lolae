package io.lolae.api.run;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RunRepository extends JpaRepository<Run, UUID> {

    Optional<Run> findByTranscriptHash(String transcriptHash);

    @EntityGraph(attributePaths = "actions")
    Optional<Run> findWithActionsById(UUID id);
}
