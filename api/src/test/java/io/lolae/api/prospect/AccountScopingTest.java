package io.lolae.api.prospect;

import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.run.Run;
import io.lolae.api.run.RunService;
import io.lolae.api.run.RunSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cross-account isolation (the read-leak fix): prospects and runs are scoped to the account, so one
 * account's list/detail/domain queries never return another account's data, and a detail lookup by id
 * from the wrong account is a not-found (ids can't be probed across accounts).
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class AccountScopingTest {

    @Autowired
    private ProspectService prospectService;

    @Autowired
    private RunService runService;

    @Test
    void prospectsAreVisibleOnlyWithinTheirAccount() {
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();

        Prospect acme = prospectService.createForMapping(accountA, userA, "Acme", List.of("acme.com"));
        Prospect beta = prospectService.createForMapping(accountB, userB, "Beta", List.of("beta.com"));

        assertThat(prospectService.list(accountA, null)).extracting(Prospect::getId)
                .contains(acme.getId()).doesNotContain(beta.getId());
        assertThat(prospectService.list(accountA, "beta")).isEmpty();

        // Detail by id is account-scoped — the other account's id resolves to empty (→ 404 at the controller).
        assertThat(prospectService.find(beta.getId(), accountA)).isEmpty();
        assertThat(prospectService.find(beta.getId(), accountB)).isPresent();

        // Domain resolution never crosses accounts (FR-1.7).
        assertThat(prospectService.resolveByDomain(accountA, List.of("beta.com"))).isEmpty();
        assertThat(prospectService.resolveByDomain(accountB, List.of("beta.com"))).isPresent();
    }

    @Test
    void runsAreVisibleOnlyWithinTheirAccount() {
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();

        Run a = runService.createPending(RunSource.UPLOAD, accountA, UUID.randomUUID(),
                "hash-a-" + UUID.randomUUID(), "gs://b/a.txt", null);
        Run b = runService.createPending(RunSource.UPLOAD, accountB, UUID.randomUUID(),
                "hash-b-" + UUID.randomUUID(), "gs://b/b.txt", null);

        assertThat(runService.recent(accountA, null, 50)).extracting(Run::getId)
                .contains(a.getId()).doesNotContain(b.getId());

        assertThat(runService.getWithActions(a.getId(), accountA).getId()).isEqualTo(a.getId());
        assertThatThrownBy(() -> runService.getWithActions(b.getId(), accountA))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
