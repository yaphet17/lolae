package io.lolae.api.prep.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SignalRepository extends JpaRepository<Signal, UUID> {

    Optional<Signal> findByAccountIdAndJiraKey(UUID accountId, String jiraKey);

    Optional<Signal> findByAccountIdIsNullAndJiraKey(String jiraKey);

    List<Signal> findByCountGreaterThanEqualAndPostedAtIsNull(int count);

    List<Signal> findByAccountIdAndCountGreaterThanEqualAndPostedAtIsNull(UUID accountId, int count);
}
