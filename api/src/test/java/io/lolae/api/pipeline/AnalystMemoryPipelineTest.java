package io.lolae.api.pipeline;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.analysis.ObjectionType;
import io.lolae.api.analysis.Party;
import io.lolae.api.prospect.Objection;
import io.lolae.api.prospect.ObjectionRepository;
import io.lolae.api.prospect.ObjectionStatus;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectRepository;
import io.lolae.api.run.ActionStatus;
import io.lolae.api.run.PipelineAgent;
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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;

/**
 * Phase 2 acceptance (FR-2/FR-4): call 1 builds a prospect from the analysis; call 2 for the same
 * prospect computes deltas — a resolved objection and stage progression — against the persisted memory.
 * Also proves skip-and-log (NFR-3): an un-analyzable run completes with the Analyst and Memory steps
 * skipped and no prospect written. Runs on canned fixtures, so no Vertex/ADK network is touched.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class AnalystMemoryPipelineTest {

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private RunService runService;

    @Autowired
    private ProspectRepository prospects;

    @Autowired
    private ObjectionRepository objections;

    @Autowired
    private RunRepository runs;

    @BeforeEach
    void primeTranscriptStore() {
        canned.reset();
        // Content is irrelevant here — the Analyst runs on the enqueued canned fixture, not the bytes.
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void call1BuildsProfile_call2ComputesDeltas() {
        canned.enqueue(acmeDiscovery());
        UUID run1 = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://test-bucket/t/1.txt", null).getId();
        runService.execute(run1);

        Run first = runs.findById(run1).orElseThrow();
        assertThat(first.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(first.getProspectId()).isNotNull();
        assertThat(first.getDeltas().get("firstRun")).isEqualTo(Boolean.TRUE);

        Prospect acme = prospects.findByAccountIdIsNullAndSlug("acme").orElseThrow();
        assertThat(acme.getStage()).isEqualTo("discovery");
        assertThat(acme.getDealHealth()).isEqualTo("PROMISING");
        assertThat(objections.findByProspectId(acme.getId()))
                .hasSize(2)
                .allMatch(o -> o.getStatus() == ObjectionStatus.OPEN);

        canned.enqueue(acmeFollowUp());
        UUID run2 = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://test-bucket/t/2.txt", null).getId();
        runService.execute(run2);

        Run second = runs.findById(run2).orElseThrow();
        assertThat(second.getProspectId()).isEqualTo(acme.getId());
        assertThat(second.getDeltas().get("firstRun")).isEqualTo(Boolean.FALSE);
        assertThat(second.getDeltas().get("stageFrom")).isEqualTo("discovery");
        assertThat(second.getDeltas().get("stageTo")).isEqualTo("follow-up");
        assertThat(stringList(second, "objectionsResolved")).anyMatch(s -> s.contains("SECURITY"));
        assertThat(stringList(second, "recurringTopics")).contains("SSO");
        assertThat(stringList(second, "newTopics")).contains("rollout timeline");

        Objection security = objections.findByProspectId(acme.getId()).stream()
                .filter(o -> o.getType() == ObjectionType.SECURITY).findFirst().orElseThrow();
        assertThat(security.getStatus()).isEqualTo(ObjectionStatus.RESOLVED);
        assertThat(security.getResolvedInRun()).isEqualTo(run2);
        Objection pricing = objections.findByProspectId(acme.getId()).stream()
                .filter(o -> o.getType() == ObjectionType.PRICING).findFirst().orElseThrow();
        assertThat(pricing.getStatus()).isEqualTo(ObjectionStatus.OPEN);
    }

    @Test
    void unanalyzableRun_skipsAnalystAndMemory_butCompletes() {
        // Nothing enqueued: the Analyst's generate() throws, so the step is skipped, not fatal.
        UUID runId = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://test-bucket/t/x.txt", null).getId();
        runService.execute(runId);

        Run run = runService.getWithActions(runId);
        assertThat(run.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(run.getProspectId()).isNull();
        assertThat(run.getCallAnalysis()).isNull();
        assertThat(statusOf(run, PipelineAgent.ANALYST)).isEqualTo(ActionStatus.SKIPPED);
        assertThat(statusOf(run, PipelineAgent.MEMORY)).isEqualTo(ActionStatus.SKIPPED);
        assertThat(statusOf(run, PipelineAgent.BRIEFING)).isEqualTo(ActionStatus.SUCCEEDED);
    }

    @SuppressWarnings("unchecked")
    private List<String> stringList(Run run, String key) {
        return (List<String>) run.getDeltas().get(key);
    }

    private ActionStatus statusOf(Run run, PipelineAgent agent) {
        return run.getActions().stream()
                .filter(a -> a.getAgent() == agent).findFirst().orElseThrow().getStatus();
    }

    private String hash() {
        return UUID.randomUUID().toString();
    }

    private CallAnalysis acmeDiscovery() {
        return new CallAnalysis("Acme", CallType.DISCOVERY,
                List.of(new CallAnalysis.Participant("Jane Doe", "VP Eng", Party.PROSPECT),
                        new CallAnalysis.Participant("Sam Rep", "AE", Party.US)),
                List.of("SSO", "pricing"),
                List.of(new CallAnalysis.PainPoint("Manual onboarding", "onboarding takes us days")),
                List.of(new CallAnalysis.FeatureRequest("SSO", "SAML SSO required", "we'd need SSO before we sign")),
                List.of(new CallAnalysis.Objection(ObjectionType.SECURITY, "Needs SSO before signing",
                                "we'd need SSO before we sign"),
                        new CallAnalysis.Objection(ObjectionType.PRICING, "Budget is tight", "the price is a bit high")),
                List.of(new CallAnalysis.Commitment(Party.US, "Send SOC2 report", "this week",
                        "I'll send over our SOC2 report")),
                List.of(new CallAnalysis.ActionItem("Sam Rep", "Send SOC2", "this week", "I'll send it")),
                DealHealth.PROMISING, "Discovery call with Acme");
    }

    private CallAnalysis acmeFollowUp() {
        return new CallAnalysis("Acme", CallType.FOLLOW_UP,
                List.of(new CallAnalysis.Participant("Jane Doe", "VP Eng", Party.PROSPECT)),
                List.of("SSO", "rollout timeline"),
                List.of(),
                List.of(),
                List.of(new CallAnalysis.Objection(ObjectionType.PRICING, "Still wants a discount",
                        "can we get a better price")),
                List.of(new CallAnalysis.Commitment(Party.PROSPECT, "Loop in security team", "next week",
                        "I'll loop in our security team")),
                List.of(),
                DealHealth.STRONG, "Follow-up call with Acme");
    }
}
