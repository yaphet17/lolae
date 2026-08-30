package io.lolae.api.integration.connection;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ConnectionRepository extends JpaRepository<Connection, UUID> {

    /** A USER-scoped connection for one member within an account. */
    Optional<Connection> findByAccountIdAndUserIdAndConnectorType(UUID accountId, UUID userId, ConnectionType type);

    /** An ACCOUNT-scoped connection (shared by the account's members). */
    Optional<Connection> findByAccountIdAndConnectorTypeAndUserIdIsNull(UUID accountId, ConnectionType type);
}
