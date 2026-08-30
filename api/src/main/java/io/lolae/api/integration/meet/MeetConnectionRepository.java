package io.lolae.api.integration.meet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MeetConnectionRepository extends JpaRepository<MeetConnection, UUID> {

    Optional<MeetConnection> findByOwnerId(String ownerId);

    Optional<MeetConnection> findBySubscriptionName(String subscriptionName);

    /** Active connections whose subscription is at or past the renewal threshold, oldest expiry first. */
    List<MeetConnection> findByStatusAndSubscriptionExpireAtLessThanEqualOrderBySubscriptionExpireAtAsc(
            ConnectionStatus status, Instant threshold);
}
