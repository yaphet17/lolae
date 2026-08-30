package io.lolae.api.mapping;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.identity.CurrentPrincipal;
import io.lolae.api.identity.IdentityService;
import io.lolae.api.ingestion.MeetIngestionService;
import io.lolae.api.ingestion.MeetingSource;
import io.lolae.api.ingestion.MeetingSource.FetchedTranscript;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectService;
import io.lolae.api.run.Run;
import io.lolae.api.run.RunRepository;
import io.lolae.api.run.RunService;
import io.lolae.api.run.RunStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;

/**
 * FR-1.7 / US-3: a Meet run held in pending-mapping is resolved with one click — creating a new prospect
 * here — which binds the prospect (tenant-scoped), learns the attendee domain for next time (US-2), and
 * resumes the pipeline to completion.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class PendingMappingResolveTest {

    private static final String TENANT = "tenant-a";

    @MockitoBean
    private MeetingSource meetingSource;

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private MeetIngestionService meetIngestionService;

    @Autowired
    private PendingMappingService pendingMappingService;

    @Autowired
    private ProspectService prospectService;

    @Autowired
    private RunService runService;

    @Autowired
    private RunRepository runs;

    @Autowired
    private IdentityService identityService;

    private UUID account;
    private UUID user;

    @BeforeEach
    void setUp() {
        canned.reset();
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
        // The Meet connection owner (TENANT uid) maps to an internal account; the queue is account-scoped.
        CurrentPrincipal owner = identityService.resolve(TENANT, null, null);
        account = owner.accountId();
        user = owner.userId();
    }

    @Test
    void resolvingWithNewProspect_bindsLearnsDomainAndResumesPipeline() {
        String conference = "conf-" + UUID.randomUUID();
        stubFetch(conference, "newco.example", "lee@newco.example");
        UUID runId = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref").orElseThrow();
        assertThat(runs.findById(runId).orElseThrow().getStatus()).isEqualTo(RunStatus.PENDING_MAPPING);
        assertThat(pendingMappingService.list(account)).anyMatch(m -> m.runId().equals(runId));

        canned.enqueue(analysisFor("NewCo"));
        ResolveMappingResponse resolved = pendingMappingService.resolve(
                runId, new ResolveMappingRequest().setNewProspectName("NewCo"), account, user);
        assertThat(resolved.status()).isEqualTo(RunStatus.PENDING);

        runService.execute(runId);

        Run run = runs.findById(runId).orElseThrow();
        assertThat(run.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(run.getProspectId()).isEqualTo(resolved.prospectId());

        Prospect prospect = prospectService.find(resolved.prospectId()).orElseThrow();
        assertThat(prospect.getName()).isEqualTo("NewCo");
        assertThat(prospect.getAccountId()).isEqualTo(account);
        assertThat(prospect.getCreatedByUserId()).isEqualTo(user);
        assertThat(prospect.getDomains()).contains("newco.example");
        assertThat(prospect.getStage()).isEqualTo("discovery");
        assertThat(pendingMappingService.list(account)).noneMatch(m -> m.runId().equals(runId));

        // The learned domain now resolves a fresh call automatically — no second pending-mapping.
        String conference2 = "conf-" + UUID.randomUUID();
        stubFetch(conference2, "newco.example", "lee@newco.example");
        canned.enqueue(analysisFor("NewCo"));
        UUID run2 = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref2").orElseThrow();
        assertThat(runs.findById(run2).orElseThrow().getStatus()).isEqualTo(RunStatus.PENDING);
        assertThat(runs.findById(run2).orElseThrow().getProspectId()).isEqualTo(prospect.getId());
    }

    private void stubFetch(String conferenceId, String domain, String email) {
        Mockito.when(meetingSource.fetch(any(), any())).thenReturn(Optional.of(new FetchedTranscript(
                TENANT, conferenceId, "Meet transcript " + conferenceId, Set.of(domain),
                List.of(email), Instant.now())));
    }

    private CallAnalysis analysisFor(String prospect) {
        return new CallAnalysis(prospect, CallType.DISCOVERY, List.of(), List.of("SSO"), List.of(),
                List.of(), List.of(), List.of(), List.of(), DealHealth.PROMISING, "Meet call with " + prospect);
    }
}
