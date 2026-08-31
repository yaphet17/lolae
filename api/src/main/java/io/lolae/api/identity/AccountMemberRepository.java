package io.lolae.api.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountMemberRepository extends JpaRepository<AccountMember, AccountMember.Key> {

    /** The caller's membership of an account — present iff the user may access the account's data. */
    Optional<AccountMember> findByAccountIdAndUserId(UUID accountId, UUID userId);

    /** Every account the user belongs to (owned or, later, joined via invitation). */
    List<AccountMember> findByUserId(UUID userId);
}
