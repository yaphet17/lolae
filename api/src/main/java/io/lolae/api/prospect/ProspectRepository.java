package io.lolae.api.prospect;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProspectRepository extends JpaRepository<Prospect, UUID> {

    Optional<Prospect> findBySlug(String slug);

    List<Prospect> findByOrderByNameAsc();

    List<Prospect> findByNameContainingIgnoreCaseOrderByNameAsc(String name);
}
