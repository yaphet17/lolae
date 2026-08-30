package io.lolae.api.integration.slack;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SlackConnectionRepository extends JpaRepository<SlackConnection, UUID> {

    Optional<SlackConnection> findByOwnerId(String ownerId);
}
