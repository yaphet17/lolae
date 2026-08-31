package io.lolae.api.ingestion;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.ingestion.service.TranscriptService;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.ProspectService;
import io.lolae.api.run.domain.ProvidedContact;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.domain.RunRepository;
import io.lolae.api.run.domain.RunSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class UploadEnrichmentTest {

    private final UUID accountId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Autowired
    private Storage storage;

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private TranscriptService transcriptService;

    @Autowired
    private ProspectService prospectService;

    @Autowired
    private RunRepository runs;

    @BeforeEach
    void setUp() {
        canned.reset();
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void attendees_areStampedAsContactEmailsAndProvidedContacts() {
        UUID runId = transcriptService.ingest(RunSource.UPLOAD, accountId, userId,
                "Rep: hello " + UUID.randomUUID(), null,
                List.of(new ProvidedContact("Jane Doe", "Jane@Acme.com")));

        Run run = runs.findById(runId).orElseThrow();
        assertThat(run.getContactEmails()).containsExactly("jane@acme.com");
        assertThat(run.getProvidedContacts())
                .containsExactly(new ProvidedContact("Jane Doe", "jane@acme.com"));
    }

    @Test
    void attendeeDomainMatchingAKnownProspect_preBindsTheProspect() {
        Prospect acme = prospectService.createForMapping(accountId, userId, "Acme", List.of("acme.com"));

        UUID runId = transcriptService.ingest(RunSource.UPLOAD, accountId, userId,
                "Rep: hello " + UUID.randomUUID(), null,
                List.of(new ProvidedContact("Jane Doe", "jane@acme.com")));

        assertThat(runs.findById(runId).orElseThrow().getProspectId()).isEqualTo(acme.getId());
    }

    @Test
    void attendeeDomainWithNoKnownProspect_leavesProspectForThePipelineToResolve() {
        UUID runId = transcriptService.ingest(RunSource.UPLOAD, accountId, userId,
                "Rep: hello " + UUID.randomUUID(), null,
                List.of(new ProvidedContact("Sam", "sam@unknown-" + UUID.randomUUID() + ".com")));

        assertThat(runs.findById(runId).orElseThrow().getProspectId()).isNull();
    }
}
