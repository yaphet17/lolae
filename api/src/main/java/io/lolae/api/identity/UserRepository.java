package io.lolae.api.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** The internal identity for an Identity Platform uid, if one has been provisioned. */
    Optional<User> findByAuthProviderId(String authProviderId);

    /** Users by id, for surfacing owner display names on account-scoped rows. */
    List<User> findByIdIn(Iterable<UUID> ids);
}
