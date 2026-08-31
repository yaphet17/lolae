package io.lolae.api.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountMemberRepository extends JpaRepository<AccountMember, AccountMember.Key> {

    Optional<AccountMember> findByAccountIdAndUserId(UUID accountId, UUID userId);

    List<AccountMember> findByUserId(UUID userId);
}
