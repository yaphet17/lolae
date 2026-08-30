package io.lolae.api.integration.jira;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JiraConnectionRepository extends JpaRepository<JiraConnection, UUID> {

    Optional<JiraConnection> findByOwnerId(String ownerId);
}
