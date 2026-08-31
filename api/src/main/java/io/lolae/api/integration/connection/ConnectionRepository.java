package io.lolae.api.integration.connection;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConnectionRepository extends JpaRepository<Connection, UUID> {

    Optional<Connection> findByAccountIdAndUserIdAndConnectorType(UUID accountId, UUID userId, ConnectionType type);

    Optional<Connection> findByAccountIdAndConnectorTypeAndUserIdIsNull(UUID accountId, ConnectionType type);

    Optional<Connection> findByConnectorTypeAndExternalRef(ConnectionType type, String externalRef);

    List<Connection> findByConnectorTypeAndStatusAndExternalRefExpireAtLessThanEqualOrderByExternalRefExpireAtAsc(
            ConnectionType type, String status, Instant threshold);
}
