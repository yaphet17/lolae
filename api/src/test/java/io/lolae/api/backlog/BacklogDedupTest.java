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
 * Phase 3 acceptance (FR-5.1): the first call files a Jira ticket for a feature request; a second call
 * with the same request finds it via the pgvector index, the model judges them the same, and A4
 * <b>comments</b> instead of creating a duplicate. Runs on the log tracker + canned model (deterministic
 * content-derived embeddings), so no Jira or Vertex network is touched.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class BacklogDedupTest {

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private RunService runService;

    @Autowired
    private ActionRepository actions;

    @Autowired
    private TicketIndexStore index;

    @BeforeEach
    void setUp() {
        canned.reset();
        index.deleteAll(); // isolate dedup from tickets other tests indexed in the shared container
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void secondIdenticalRequestCommentsInsteadOfCreatingADuplicate() {
        canned.enqueue(featureCall("Widgetize", "widget-export"));
        UUID run1 = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://b/1.txt", null).getId();
        runService.execute(run1);

        List<Action> run1Actions = actions.findByRunId(run1);
        assertThat(count(run1Actions, ActionType.JIRA_CREATE)).isEqualTo(1);
        assertThat(count(run1Actions, ActionType.JIRA_UPDATE)).isZero();
        String ticketKey = run1Actions.stream().filter(a -> a.getType() == ActionType.JIRA_CREATE)
                .findFirst().orElseThrow().getRef();

        canned.enqueue(featureCall("Widgetize", "widget-export"));
        canned.enqueue(new DedupVerdict(true, "same export capability"));
        UUID run2 = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://b/2.txt", null).getId();
        runService.execute(run2);

        List<Action> run2Actions = actions.findByRunId(run2);
        assertThat(count(run2Actions, ActionType.JIRA_CREATE)).isZero();
        assertThat(count(run2Actions, ActionType.JIRA_UPDATE)).isEqualTo(1);
        assertThat(run2Actions.stream().filter(a -> a.getType() == ActionType.JIRA_UPDATE)
                .findFirst().orElseThrow().getRef()).isEqualTo(ticketKey);
    }

    private long count(List<Action> actions, ActionType type) {
        return actions.stream().filter(a -> a.getType() == type).count();
    }

    private CallAnalysis featureCall(String prospect, String feature) {
        return new CallAnalysis(prospect, CallType.DISCOVERY, List.of(), List.of(feature),
                List.of(),
                List.of(new CallAnalysis.FeatureRequest(feature, feature + " capability", "we need " + feature)),
                List.of(), List.of(), List.of(), DealHealth.PROMISING, "call about " + feature);
    }

    private String hash() {
        return UUID.randomUUID().toString();
    }
}
