package io.lolae.api.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByAuthProviderId(String authProviderId);

    List<User> findByIdIn(Iterable<UUID> ids);
}
