package io.lolae.api.prospect;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProspectRepository extends JpaRepository<Prospect, UUID> {

    /** A prospect by id within an account — the account-scoped detail lookup (returns empty across accounts). */
    Optional<Prospect> findByIdAndAccountId(UUID id, UUID accountId);

    /** Name→slug resolution within an account (the pipeline's create-or-merge path). */
    Optional<Prospect> findByAccountIdAndSlug(UUID accountId, String slug);

    /** Name→slug resolution in the webhook's null-account space (no user session, no account). */
    Optional<Prospect> findByAccountIdIsNullAndSlug(String slug);

    /**
     * The account's prospect that owns {@code domain} (JSONB containment on the domains array), if any
     * (FR-1.7). Scoped to the account so one customer's call never resolves onto another's prospect.
     */
    @Query(value = "SELECT * FROM prospects WHERE account_id = :accountId "
            + "AND domains @> jsonb_build_array(:domain) LIMIT 1", nativeQuery = true)
    Optional<Prospect> findByAccountIdAndDomain(@Param("accountId") UUID accountId, @Param("domain") String domain);

    /** The account's prospects by name (FR-7 list). */
    List<Prospect> findByAccountIdOrderByNameAsc(UUID accountId);

    /** The account's prospects whose name matches {@code q} (FR-7 autocomplete). */
    List<Prospect> findByAccountIdAndNameContainingIgnoreCaseOrderByNameAsc(UUID accountId, String name);
}
