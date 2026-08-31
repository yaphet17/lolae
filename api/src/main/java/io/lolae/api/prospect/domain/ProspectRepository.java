package io.lolae.api.prospect.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProspectRepository extends JpaRepository<Prospect, UUID> {

    Optional<Prospect> findByIdAndAccountId(UUID id, UUID accountId);

    Optional<Prospect> findByAccountIdAndSlug(UUID accountId, String slug);

    Optional<Prospect> findByAccountIdIsNullAndSlug(String slug);

    @Query(value = "SELECT * FROM prospects WHERE account_id = :accountId "
            + "AND domains @> jsonb_build_array(:domain) LIMIT 1", nativeQuery = true)
    Optional<Prospect> findByAccountIdAndDomain(@Param("accountId") UUID accountId, @Param("domain") String domain);

    List<Prospect> findByAccountIdOrderByNameAsc(UUID accountId);

    List<Prospect> findByAccountIdAndNameContainingIgnoreCaseOrderByNameAsc(UUID accountId, String name);
}
