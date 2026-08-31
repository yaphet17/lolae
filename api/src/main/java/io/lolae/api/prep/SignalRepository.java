package io.lolae.api.prep;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SignalRepository extends JpaRepository<Signal, UUID> {

    /** The account's signal for a ticket, for upserting demand (webhook null-account space below). */
    Optional<Signal> findByAccountIdAndJiraKey(UUID accountId, String jiraKey);

    Optional<Signal> findByAccountIdIsNullAndJiraKey(String jiraKey);

    /** Every signal at/over the threshold not yet announced — the scheduled tick posts these once. */
    List<Signal> findByCountGreaterThanEqualAndPostedAtIsNull(int count);

    /** The account's signals at/over the threshold not yet announced — the on-demand tick posts these. */
    List<Signal> findByAccountIdAndCountGreaterThanEqualAndPostedAtIsNull(UUID accountId, int count);
}
