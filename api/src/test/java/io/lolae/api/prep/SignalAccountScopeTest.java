package io.lolae.api.prep;

import io.lolae.api.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cross-prospect signals are per-account (FR-6.3): two accounts that share a ticket key never merge into
 * one cross-account signal, the count is each account's own distinct prospects, and posting one account's
 * signals never announces (or touches) another's. Runs on the default log messenger — no Slack network.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class SignalAccountScopeTest {

    @Autowired
    private SignalService signalService;

    @Autowired
    private SignalRepository signals;

    @BeforeEach
    void clean() {
        signals.deleteAll();
    }

    @Test
    void twoAccountsSharingATicketKeyGetSeparateSignals() {
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();
        String key = "PROJ-1"; // same key in both accounts' (own) trackers

        // Account A: three distinct prospects ask for it → reaches the default threshold of 3.
        signalService.recordDemand(accountA, key, "url", "audit export", UUID.randomUUID());
        signalService.recordDemand(accountA, key, "url", "audit export", UUID.randomUUID());
        signalService.recordDemand(accountA, key, "url", "audit export", UUID.randomUUID());
        // Account B: the same ticket key, one prospect → a separate signal, well under threshold.
        signalService.recordDemand(accountB, key, "url", "audit export", UUID.randomUUID());

        assertThat(signals.findAll()).hasSize(2); // not one cross-account aggregate
        assertThat(signals.findByAccountIdAndJiraKey(accountA, key).orElseThrow().getCount()).isEqualTo(3);
        assertThat(signals.findByAccountIdAndJiraKey(accountB, key).orElseThrow().getCount()).isEqualTo(1);

        // Account B has nothing due; account A posts its one signal; B is untouched.
        assertThat(signalService.postNewSignals(accountB)).isEmpty();
        assertThat(signalService.postNewSignals(accountA)).hasSize(1);
        assertThat(signals.findByAccountIdAndJiraKey(accountB, key).orElseThrow().getPostedAt()).isNull();
    }

    @Test
    void aProspectCountedTwiceInAnAccountDoesNotInflateTheCount() {
        UUID account = UUID.randomUUID();
        UUID prospect = UUID.randomUUID();

        signalService.recordDemand(account, "PROJ-9", "url", "sso", prospect);
        signalService.recordDemand(account, "PROJ-9", "url", "sso", prospect);

        assertThat(signals.findByAccountIdAndJiraKey(account, "PROJ-9").orElseThrow().getCount()).isEqualTo(1);
    }
}
