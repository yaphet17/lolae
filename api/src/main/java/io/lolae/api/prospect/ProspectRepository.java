package io.lolae.api.prospect;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProspectRepository extends JpaRepository<Prospect, UUID> {

    Optional<Prospect> findBySlug(String slug);

    /**
     * The tenant's prospect that owns {@code domain} (JSONB containment on the domains array), if any
     * (FR-1.7). Scoped to the tenant so one customer's call never resolves onto another's prospect.
     */
    @Query(value = "SELECT * FROM prospects WHERE tenant_id = :tenantId "
            + "AND domains @> jsonb_build_array(:domain) LIMIT 1", nativeQuery = true)
    Optional<Prospect> findByTenantIdAndDomain(@Param("tenantId") String tenantId, @Param("domain") String domain);

    List<Prospect> findByOrderByNameAsc();

    List<Prospect> findByNameContainingIgnoreCaseOrderByNameAsc(String name);
}
