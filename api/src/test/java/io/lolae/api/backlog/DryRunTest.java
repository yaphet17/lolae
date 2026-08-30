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
 * FR-5.3 / DC-3: with {@code lolae.dry-run=true} (and the default log providers) a run completes with its
 * Jira and Slack actions recorded but marked {@code simulated=true} — no external call, no flag checked
 * in business logic (the log adapters report {@code simulated()} and the orchestrator records it).
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest(properties = "lolae.dry-run=true")
class DryRunTest {

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private RunService runService;

    @Autowired
    private ActionRepository actions;

    @BeforeEach
    void setUp() {
        canned.reset();
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void dryRunCompletesWithSimulatedActionsOnly() {
        canned.enqueue(featureCall());
        UUID runId = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://b/dry.txt", null).getId();
        runService.execute(runId);

        List<Action> entries = actions.findByRunId(runId);
        assertThat(runService.getWithActions(runId).getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(entries).filteredOn(a -> a.getType() == ActionType.JIRA_CREATE)
                .isNotEmpty().allMatch(Action::isSimulated);
        assertThat(entries).filteredOn(a -> a.getType() == ActionType.SLACK_POST)
                .isNotEmpty().allMatch(Action::isSimulated);
    }

    private CallAnalysis featureCall() {
        return new CallAnalysis("DryCo", CallType.DISCOVERY, List.of(), List.of("dryrun-widget"),
                List.of(),
                List.of(new CallAnalysis.FeatureRequest("dryrun-widget", "a dry run widget", "we need dryrun-widget")),
                List.of(), List.of(), List.of(), DealHealth.PROMISING, "call about dryrun-widget");
    }

    private String hash() {
        return UUID.randomUUID().toString();
    }
}
