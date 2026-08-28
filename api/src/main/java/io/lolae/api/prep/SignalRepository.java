package io.lolae.api.prep;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SignalRepository extends JpaRepository<Signal, UUID> {

    Optional<Signal> findByJiraKey(String jiraKey);

    /** Signals that have reached the threshold but were never announced — the Prep agent posts these once. */
    List<Signal> findByCountGreaterThanEqualAndPostedAtIsNull(int count);
}
