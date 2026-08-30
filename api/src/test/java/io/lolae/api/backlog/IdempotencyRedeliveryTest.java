package io.lolae.api.backlog;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.run.Action;
import io.lolae.api.run.ActionRepository;
import io.lolae.api.run.ActionType;
import io.lolae.api.run.Run;
import io.lolae.api.run.RunRepository;
import io.lolae.api.run.RunSource;
import io.lolae.api.run.RunService;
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
 * NFR-2: re-running the pipeline for an already-processed run performs zero new external side effects.
 * The action ledger is consulted before each side effect — A4 skips a feature already actioned in the
 * run and A5 posts at most one briefing — so a redelivered Pub/Sub message never double-files or
 * double-posts, even when the run is re-driven from a non-terminal state.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class IdempotencyRedeliveryTest {

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private RunService runService;

    @Autowired
    private RunRepository runs;

    @Autowired
    private ActionRepository actions;

    @Autowired
    private TicketIndexStore index;

    @BeforeEach
    void setUp() {
        canned.reset();
        index.deleteAll(); // isolate from tickets other tests indexed in the shared container
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void reprocessingARunAddsNoNewTicketsOrPosts() {
        canned.enqueue(featureCall());
        canned.enqueue(featureCall()); // second execution re-analyzes; the ledger guards the side effects
        UUID runId = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://b/idem.txt", null).getId();

        runService.execute(runId);
        assertThat(count(runId, ActionType.JIRA_CREATE)).isEqualTo(1);
        assertThat(count(runId, ActionType.SLACK_POST)).isEqualTo(1);

        // Simulate Pub/Sub redelivery of a run left non-terminal (bypasses the COMPLETED short-circuit).
        Run run = runs.findById(runId).orElseThrow();
        runs.save(run.setStatus(RunStatus.RUNNING));
        runService.execute(runId);

        assertThat(count(runId, ActionType.JIRA_CREATE)).isEqualTo(1);
        assertThat(count(runId, ActionType.SLACK_POST)).isEqualTo(1);
    }

    private long count(UUID runId, ActionType type) {
        List<Action> entries = actions.findByRunId(runId);
        return entries.stream().filter(a -> a.getType() == type).count();
    }

    private CallAnalysis featureCall() {
        return new CallAnalysis("IdemCo", CallType.DISCOVERY, List.of(), List.of("audit-export"),
                List.of(),
                List.of(new CallAnalysis.FeatureRequest("audit-export", "audit log export", "we need audit-export")),
                List.of(), List.of(), List.of(), DealHealth.PROMISING, "call about audit-export");
    }

    private String hash() {
        return UUID.randomUUID().toString();
    }
}
