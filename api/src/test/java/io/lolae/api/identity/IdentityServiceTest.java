package io.lolae.api.identity;

import io.lolae.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Just-in-time provisioning (Phase 1 identity foundation): the first time an Identity Platform uid is
 * seen, a user is created with a personal account it owns and is an OWNER member of; a second resolve of
 * the same uid returns the same identity, and two uids never collide onto the same account.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class IdentityServiceTest {

    @Autowired
    private IdentityService identity;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private AccountMemberRepository members;

    @Test
    void provisionsUserAccountAndOwnerMembershipOnFirstResolve() {
        String uid = "gip-" + UUID.randomUUID();

        CurrentPrincipal principal = identity.resolve(uid, "alice@example.com", "Alice");

        assertThat(principal.userId()).isNotNull();
        assertThat(principal.accountId()).isNotNull();
        assertThat(principal.role()).isEqualTo(AccountRole.OWNER);

        assertThat(accounts.findById(principal.accountId()))
                .get()
                .satisfies(account -> assertThat(account.getOwnerUserId()).isEqualTo(principal.userId()));
        assertThat(members.findByAccountIdAndUserId(principal.accountId(), principal.userId()))
                .get()
                .satisfies(member -> assertThat(member.getRole()).isEqualTo(AccountRole.OWNER));
    }

    @Test
    void resolveIsIdempotentForTheSameUid() {
        String uid = "gip-" + UUID.randomUUID();

        CurrentPrincipal first = identity.resolve(uid, "bob@example.com", "Bob");
        CurrentPrincipal second = identity.resolve(uid, "bob@example.com", "Bob");

        assertThat(second.userId()).isEqualTo(first.userId());
        assertThat(second.accountId()).isEqualTo(first.accountId());
    }

    @Test
    void differentUsersGetSeparateAccounts() {
        CurrentPrincipal one = identity.resolve("gip-" + UUID.randomUUID(), "c@example.com", "Carol");
        CurrentPrincipal two = identity.resolve("gip-" + UUID.randomUUID(), "d@example.com", "Dave");

        assertThat(one.userId()).isNotEqualTo(two.userId());
        assertThat(one.accountId()).isNotEqualTo(two.accountId());
    }

    @Test
    void backfillsBlankProfileWithoutOverwriting() {
        String uid = "gip-" + UUID.randomUUID();
        identity.resolve(uid, null, null);

        CurrentPrincipal principal = identity.resolve(uid, "late@example.com", "Late Name");

        assertThat(identity.findUser(principal.userId()))
                .get()
                .satisfies(user -> {
                    assertThat(user.getEmail()).isEqualTo("late@example.com");
                    assertThat(user.getDisplayName()).isEqualTo("Late Name");
                });
    }
}
