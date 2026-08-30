package io.lolae.api.integration.connection;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConnectionRepository extends JpaRepository<Connection, UUID> {

    /** A USER-scoped connection for one member within an account. */
    Optional<Connection> findByAccountIdAndUserIdAndConnectorType(UUID accountId, UUID userId, ConnectionType type);

    /** An ACCOUNT-scoped connection (shared by the account's members). */
    Optional<Connection> findByAccountIdAndConnectorTypeAndUserIdIsNull(UUID accountId, ConnectionType type);

    /** Routes an inbound event to the connection whose external_ref delivered it (e.g. a Meet subscription). */
    Optional<Connection> findByConnectorTypeAndExternalRef(ConnectionType type, String externalRef);

    /** Connections of a type whose external_ref is at or past a renewal threshold, oldest expiry first. */
    List<Connection> findByConnectorTypeAndStatusAndExternalRefExpireAtLessThanEqualOrderByExternalRefExpireAtAsc(
            ConnectionType type, String status, Instant threshold);
}
