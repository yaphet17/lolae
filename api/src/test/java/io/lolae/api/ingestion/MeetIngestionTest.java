package io.lolae.api.ingestion;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.ingestion.MeetingSource.FetchedTranscript;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectService;
import io.lolae.api.run.Run;
import io.lolae.api.run.RunRepository;
import io.lolae.api.run.RunService;
import io.lolae.api.run.RunSource;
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
 * Phase 6 acceptance (FR-1.1/1.5/1.6/1.7), multi-tenant: a Meet transcript whose external attendee domain
 * is a known prospect of that tenant runs the full pipeline with no human action; an unknown domain is held
 * in pending-mapping rather than guessed (US-3); a domain known to a different tenant does not resolve
 * (isolation); a redelivered event for the same conference record is not reprocessed. Runs on the canned
 * model and mocked GCS/Pub/Sub, so no Google network is touched.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class MeetIngestionTest {

    // Each Meet connection carries its owning account/user; the source stubs supply them directly.
    private final UUID accountA = UUID.randomUUID();
    private final UUID userA = UUID.randomUUID();
    private final UUID accountB = UUID.randomUUID();
    private final UUID userB = UUID.randomUUID();

    @MockitoBean
    private MeetingSource meetingSource;

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private MeetIngestionService meetIngestionService;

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
    void knownDomain_runsPipelineBoundToTheResolvedProspect() {
        Prospect acme = prospectService.createForMapping(accountA, userA, "Acme", List.of("acme.com"));
        String conference = "conf-" + UUID.randomUUID();
        stubFetch(accountA, userA, conference, Set.of("acme.com"), List.of("jane@acme.com"));
        canned.enqueue(analysisFor("Acme"));

        UUID runId = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref").orElseThrow();
        runService.execute(runId);

        Run run = runs.findById(runId).orElseThrow();
        assertThat(run.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(run.getSource()).isEqualTo(RunSource.MEET);
        assertThat(run.getAccountId()).isEqualTo(accountA);
        assertThat(run.getMeetConferenceId()).isEqualTo(conference);
        assertThat(run.getProspectId()).isEqualTo(acme.getId());
    }

    @Test
    void unknownDomain_isHeldInPendingMapping_notGuessed() {
        String conference = "conf-" + UUID.randomUUID();
        stubFetch(accountA, userA, conference, Set.of("stranger.io"), List.of("dana@stranger.io"));

        UUID runId = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref").orElseThrow();

        Run run = runs.findById(runId).orElseThrow();
        assertThat(run.getStatus()).isEqualTo(RunStatus.PENDING_MAPPING);
        assertThat(run.getAccountId()).isEqualTo(accountA);
        assertThat(run.getProspectId()).isNull();
        assertThat(run.getPendingContext().get("attendeeDomains")).isEqualTo(List.of("stranger.io"));
    }

    @Test
    void domainKnownToAnotherTenant_doesNotResolve() {
        prospectService.createForMapping(accountA, userA, "Acme", List.of("acme.com"));
        String conference = "conf-" + UUID.randomUUID();
        // Same domain, but the event belongs to tenant B — must not resolve onto tenant A's prospect.
        stubFetch(accountB, userB, conference, Set.of("acme.com"), List.of("jane@acme.com"));

        UUID runId = meetIngestionService.onTranscriptGenerated("subscriptions/b", "ref").orElseThrow();

        Run run = runs.findById(runId).orElseThrow();
        assertThat(run.getStatus()).isEqualTo(RunStatus.PENDING_MAPPING);
        assertThat(run.getAccountId()).isEqualTo(accountB);
        assertThat(run.getProspectId()).isNull();
    }

    @Test
    void redeliveredEventForSameConference_isNotReprocessed() {
        String conference = "conf-" + UUID.randomUUID();
        stubFetch(accountA, userA, conference, Set.of("stranger.io"), List.of("dana@stranger.io"));

        UUID first = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref").orElseThrow();
        long before = runs.count();
        UUID second = meetIngestionService.onTranscriptGenerated("subscriptions/a", "ref").orElseThrow();

        assertThat(second).isEqualTo(first);
        assertThat(runs.count()).isEqualTo(before);
    }

    private void stubFetch(UUID accountId, UUID userId, String conferenceId, Set<String> domains, List<String> emails) {
        Mockito.when(meetingSource.fetch(any(), any())).thenReturn(Optional.of(new FetchedTranscript(
                accountId, userId, conferenceId, "Meet transcript " + conferenceId, domains, emails, Instant.now())));
    }

    private CallAnalysis analysisFor(String prospect) {
        return new CallAnalysis(prospect, CallType.DISCOVERY, List.of(), List.of("SSO"), List.of(),
                List.of(), List.of(), List.of(), List.of(), DealHealth.PROMISING, "Meet call with " + prospect);
    }
}
