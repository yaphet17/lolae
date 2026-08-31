package io.lolae.api.run;

import io.lolae.api.run.domain.Run;
import io.lolae.api.run.domain.RunSource;
import io.lolae.api.run.service.RunService;

import io.lolae.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class TenantTranscriptDedupTest {

    @Autowired
    private RunService runService;

    @Test
    void sameTranscriptDifferentAccountsAreSeparateRuns() {
        UUID accountA = UUID.randomUUID();
        UUID accountB = UUID.randomUUID();
        String hash = "hash-" + UUID.randomUUID();
        Run a = runService.createPending(RunSource.UPLOAD, accountA, null, hash, "gs://b/a.txt", null);
        Run b = runService.createPending(RunSource.UPLOAD, accountB, null, hash, "gs://b/b.txt", null);

        assertThat(b.getId()).isNotEqualTo(a.getId());
        assertThat(runService.findByTranscriptHashForAccount(accountA, hash)).get()
                .extracting(Run::getId).isEqualTo(a.getId());
        assertThat(runService.findByTranscriptHashForAccount(accountB, hash)).get()
                .extracting(Run::getId).isEqualTo(b.getId());
    }

    @Test
    void webhookDedupsInTheNullAccountSpace_andDoesNotSeeAccountRuns() {
        UUID accountA = UUID.randomUUID();
        String hash = "hash-" + UUID.randomUUID();
        Run webhook = runService.createPending(RunSource.WEBHOOK, null, null, hash, "gs://b/w.txt", null);
        runService.createPending(RunSource.UPLOAD, accountA, null, hash, "gs://b/a.txt", null);

        assertThat(runService.findByTranscriptHashForAccount(null, hash)).get()
                .extracting(Run::getId).isEqualTo(webhook.getId());
    }
}
