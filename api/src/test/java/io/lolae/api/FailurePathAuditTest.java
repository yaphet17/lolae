package io.lolae.api;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.backlog.TicketIndexStore;
import io.lolae.api.backlog.TicketTracker;
import io.lolae.api.backlog.TicketTracker.TicketRef;
import io.lolae.api.backlog.TicketTrackers;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.run.Action;
import io.lolae.api.run.ActionRepository;
import io.lolae.api.run.ActionStatus;
import io.lolae.api.run.ActionType;
import io.lolae.api.run.PipelineAgent;
import io.lolae.api.run.RunService;
import io.lolae.api.run.RunSource;
import io.lolae.api.run.RunStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;

/**
 * NFR-3 failure-path audit: a forced Jira / Slack / Vertex(model) outage skips only the affected agent
 * step (recorded SKIPPED on the ledger — skip-and-log), the run still reaches COMPLETED, and the Slack
 * briefing reports the gap ("what could not be done"). This drives the failures through the real
 * {@link io.lolae.api.run.Orchestrator}, complementing {@code BriefingCompositionTest} (which unit-tests
 * the gap wording) and {@code IdempotencyRedeliveryTest} (NFR-2).
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class FailurePathAuditTest {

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

    // The pipeline resolves its ports per tenant; mock the resolvers to hand back one controllable adapter.
    @MockitoBean
    private TicketTrackers trackers;

    @MockitoBean
    private TeamMessengers messengers;

    private final TicketTracker tickets = Mockito.mock(TicketTracker.class);
    private final TeamMessenger messenger = Mockito.mock(TeamMessenger.class);

    @BeforeEach
    void setUp() {
        canned.reset();
        index.deleteAll(); // shared container — isolate from other tests' indexed tickets
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
        Mockito.when(trackers.forOwner(any(), any())).thenReturn(tickets);
        Mockito.when(messengers.forAccount(any())).thenReturn(messenger);
        // Healthy defaults for the ports; each test overrides the one it takes down.
        Mockito.when(tickets.simulated()).thenReturn(false);
        Mockito.when(tickets.search(any())).thenReturn(List.of());
        Mockito.when(tickets.create(any()))
                .thenReturn(new TicketRef("ACME-1", "https://acme.atlassian.net/browse/ACME-1"));
        Mockito.when(messenger.simulated()).thenReturn(false);
        Mockito.when(messenger.post(any(), any()))
                .thenReturn(new MessageRef("#lolae-briefings", "1700000000.0001", "https://slack/1"));
    }

    @Test
    void jiraOutageSkipsBacklogButRunCompletesAndBriefingReportsGap() {
        canned.enqueue(featureCall());
        Mockito.when(tickets.create(any())).thenThrow(new RuntimeException("jira 503"));

        UUID runId = execute();

        assertThat(runService.getWithActions(runId).getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(statusOf(runId, PipelineAgent.BACKLOG, ActionType.AGENT_STEP)).isEqualTo(ActionStatus.SKIPPED);
        assertThat(count(runId, ActionType.JIRA_CREATE)).isZero();
        assertThat(count(runId, ActionType.SLACK_POST)).isEqualTo(1); // briefing still posts
        assertThat(postedBriefing())
                .contains("What could not be done")
                .contains("Backlog step was skipped");
    }

    @Test
    void slackOutageSkipsBriefingButRunStillCompletes() {
        canned.enqueue(featureCall());
        Mockito.when(messenger.post(any(), any())).thenThrow(new RuntimeException("slack 500"));

        UUID runId = execute();

        assertThat(runService.getWithActions(runId).getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(statusOf(runId, PipelineAgent.BRIEFING, ActionType.SLACK_POST)).isEqualTo(ActionStatus.SKIPPED);
        assertThat(count(runId, ActionType.JIRA_CREATE)).isEqualTo(1); // backlog succeeded before the briefing
    }

    @Test
    void modelOutageSkipsAnalystButRunCompletesWithGracefulBriefing() {
        // Nothing enqueued: the canned model throws on generate — a stand-in for a Vertex outage.
        UUID runId = execute();

        assertThat(runService.getWithActions(runId).getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(statusOf(runId, PipelineAgent.ANALYST, ActionType.AGENT_STEP)).isEqualTo(ActionStatus.SKIPPED);
        assertThat(statusOf(runId, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE)).isEqualTo(ActionStatus.SKIPPED);
        assertThat(count(runId, ActionType.JIRA_CREATE)).isZero();
        assertThat(count(runId, ActionType.SLACK_POST)).isEqualTo(1); // graceful unattributed briefing still posts
        assertThat(postedBriefing()).contains("Analyst step was skipped");
    }

    private UUID execute() {
        UUID runId = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://b/audit.txt", null).getId();
        runService.execute(runId);
        return runId;
    }

    private String postedBriefing() {
        ArgumentCaptor<TeamMessage> captor = ArgumentCaptor.forClass(TeamMessage.class);
        Mockito.verify(messenger).post(any(), captor.capture());
        return captor.getValue().blocks().stream()
                .filter(b -> b instanceof Section)
                .map(b -> ((Section) b).markdown())
                .reduce("", (a, b) -> a + "\n" + b);
    }

    private ActionStatus statusOf(UUID runId, PipelineAgent agent, ActionType type) {
        return actions.findByRunId(runId).stream()
                .filter(a -> a.getAgent() == agent && a.getType() == type)
                .map(Action::getStatus)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no ledger entry for " + agent + "/" + type));
    }

    private long count(UUID runId, ActionType type) {
        return actions.findByRunId(runId).stream().filter(a -> a.getType() == type).count();
    }

    private CallAnalysis featureCall() {
        return new CallAnalysis("AuditCo", CallType.DISCOVERY, List.of(), List.of("audit-widget"),
                List.of(),
                List.of(new CallAnalysis.FeatureRequest("audit-widget", "an audit widget", "we need audit-widget")),
                List.of(), List.of(), List.of(), DealHealth.PROMISING, "call about audit-widget");
    }

    private String hash() {
        return UUID.randomUUID().toString();
    }
}
