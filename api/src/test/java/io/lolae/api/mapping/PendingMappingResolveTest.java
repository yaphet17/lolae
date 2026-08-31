package io.lolae.api.mapping;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.ingestion.domain.MeetingSource.FetchedTranscript;
import io.lolae.api.ingestion.domain.MeetingSource;
import io.lolae.api.ingestion.service.MeetIngestionService;
import io.lolae.api.mapping.service.PendingMappingService;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.ProspectService;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.domain.RunRepository;
import io.lolae.api.run.domain.RunStatus;
import io.lolae.api.run.service.RunService;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class PendingMappingResolveTest {

    // The Meet connection carries its owning account/user; the source stub supplies them directly.
    private final UUID account = UUID.randomUUID();
    private final UUID user = UUID.randomUUID();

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

    @BeforeEach
    void setUp() {
        canned.reset();
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void resolvingWithNewProspect_bindsLearnsDomainAndResumesPipeline() {
        String conference = "conf-" + UUID.randomUUID();
        stubFetch(conference, "newco.example", "lee@newco.example");
        UUID runId = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref").orElseThrow();
        assertThat(runs.findById(runId).orElseThrow().getStatus()).isEqualTo(RunStatus.PENDING_MAPPING);
        assertThat(pendingMappingService.list(account)).anyMatch(m -> m.getId().equals(runId));

        canned.enqueue(analysisFor("NewCo"));
        Run resolved = pendingMappingService.resolve(runId, null, "NewCo", account, user);
        assertThat(resolved.getStatus()).isEqualTo(RunStatus.PENDING);

        runService.execute(runId);

        Run run = runs.findById(runId).orElseThrow();
        assertThat(run.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(run.getProspectId()).isEqualTo(resolved.getProspectId());

        Prospect prospect = prospectService.find(resolved.getProspectId()).orElseThrow();
        assertThat(prospect.getName()).isEqualTo("NewCo");
        assertThat(prospect.getAccountId()).isEqualTo(account);
        assertThat(prospect.getCreatedByUserId()).isEqualTo(user);
        assertThat(prospect.getDomains()).contains("newco.example");
        assertThat(prospect.getStage()).isEqualTo("discovery");
        assertThat(pendingMappingService.list(account)).noneMatch(m -> m.getId().equals(runId));

        // The learned domain now resolves a fresh call automatically — no second pending-mapping.
        String conference2 = "conf-" + UUID.randomUUID();
        stubFetch(conference2, "newco.example", "lee@newco.example");
        canned.enqueue(analysisFor("NewCo"));
        UUID run2 = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref2").orElseThrow();
        assertThat(runs.findById(run2).orElseThrow().getStatus()).isEqualTo(RunStatus.PENDING);
        assertThat(runs.findById(run2).orElseThrow().getProspectId()).isEqualTo(prospect.getId());
    }

    @Test
    void resolvingToExistingProspect_learnsAttendeeDomains() {
        stubFetch("conf-" + UUID.randomUUID(), "existing.example", "sam@existing.example");
        UUID runId = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref-exist").orElseThrow();
        Prospect existing = prospectService.createForMapping(account, user, "ExistingCo", List.of("other.example"));

        Run resolved = pendingMappingService.resolve(runId, existing.getId(), null, account, user);

        assertThat(resolved.getStatus()).isEqualTo(RunStatus.PENDING);
        assertThat(resolved.getProspectId()).isEqualTo(existing.getId());
        assertThat(prospectService.find(existing.getId()).orElseThrow().getDomains())
                .contains("other.example", "existing.example");
    }

    @Test
    void resolveRejectsAmbiguousChoiceAndForeignProspects() {
        stubFetch("conf-" + UUID.randomUUID(), "reject.example", "kim@reject.example");
        UUID runId = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref-reject").orElseThrow();

        assertThatThrownBy(() -> pendingMappingService.resolve(runId, null, null, account, user))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> pendingMappingService.resolve(runId, UUID.randomUUID(), "AlsoNew", account, user))
                .isInstanceOf(BadRequestException.class);

        Prospect foreign = prospectService.createForMapping(UUID.randomUUID(), user, "Foreign", List.of());
        assertThatThrownBy(() -> pendingMappingService.resolve(runId, foreign.getId(), null, account, user))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(runs.findById(runId).orElseThrow().getStatus()).isEqualTo(RunStatus.PENDING_MAPPING);
    }

    private void stubFetch(String conferenceId, String domain, String email) {
        Mockito.when(meetingSource.fetch(any(), any())).thenReturn(Optional.of(new FetchedTranscript(
                account, user, conferenceId, "Meet transcript " + conferenceId, Set.of(domain),
                List.of(email), Instant.now())));
    }

    private CallAnalysis analysisFor(String prospect) {
        return new CallAnalysis(prospect, CallType.DISCOVERY, List.of(), List.of("SSO"), List.of(),
                List.of(), List.of(), List.of(), List.of(), DealHealth.PROMISING, "Meet call with " + prospect);
    }
}
