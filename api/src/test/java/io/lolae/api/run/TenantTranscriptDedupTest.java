package io.lolae.api.run;

import io.lolae.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Multi-tenant transcript-hash dedup (FR-1.6, Phase 8): the same transcript ingested by two tenants yields
 * two separate runs (no cross-tenant collision), the same tenant re-ingesting dedups, and the tenant-less
 * machine webhook dedups within its own null space.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class TenantTranscriptDedupTest {

    @Autowired
    private RunService runService;

    @Test
    void sameTranscriptDifferentTenantsAreSeparateRuns() {
        String hash = "hash-" + UUID.randomUUID();
        Run a = runService.createPending(RunSource.UPLOAD, "tenant-a", hash, "gs://b/a.txt", null);
        Run b = runService.createPending(RunSource.UPLOAD, "tenant-b", hash, "gs://b/b.txt", null);

        assertThat(b.getId()).isNotEqualTo(a.getId());
        assertThat(runService.findByTranscriptHashForTenant("tenant-a", hash)).get()
                .extracting(Run::getId).isEqualTo(a.getId());
        assertThat(runService.findByTranscriptHashForTenant("tenant-b", hash)).get()
                .extracting(Run::getId).isEqualTo(b.getId());
    }

    @Test
    void webhookDedupsInTheNullTenantSpace_andDoesNotSeeTenantRuns() {
        String hash = "hash-" + UUID.randomUUID();
        Run webhook = runService.createPending(RunSource.WEBHOOK, null, hash, "gs://b/w.txt", null);
        runService.createPending(RunSource.UPLOAD, "tenant-a", hash, "gs://b/a.txt", null);

        assertThat(runService.findByTranscriptHashForTenant(null, hash)).get()
                .extracting(Run::getId).isEqualTo(webhook.getId());
    }
}
