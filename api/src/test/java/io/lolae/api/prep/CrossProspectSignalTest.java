package io.lolae.api.prep;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.backlog.DedupVerdict;
import io.lolae.api.backlog.TicketIndexStore;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.prep.PrepService.PrepSummary;
import io.lolae.api.run.RunSource;
import io.lolae.api.run.RunService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;

/**
 * Phase 4 acceptance (FR-6.3, US-6): the same feature asked for across ≥N prospects (default 3) becomes
 * a cross-prospect signal — the A4 embedding dedup converges the recurring ask onto one ticket, the
 * signal counts the distinct prospects, and a prep tick posts it once, linking the prospects and the
 * Jira ticket. Runs on the log tracker + canned model — no Jira/Slack/Vertex network.
 */
@Import({TestcontainersConfiguration.class, CrossProspectSignalTest.CapturingMessengerConfig.class})
@ActiveProfiles("test")
@SpringBootTest
class CrossProspectSignalTest {

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private RunService runService;

    @Autowired
    private PrepService prepService;

    @Autowired
    private SignalRepository signals;

    @Autowired
    private TicketIndexStore index;

    @Autowired
    private CapturingMessenger messenger;

    @BeforeEach
    void setUp() {
        canned.reset();
        messenger.captured.clear();
        signals.deleteAll();
        index.deleteAll();
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void featureAskedByThreeProspectsPostsOneSignal() {
        runFeatureCall("Alpha");                       // creates the ticket
        runFeatureCall("Beta", new DedupVerdict(true, "same ask"));   // dedups onto it
        runFeatureCall("Gamma", new DedupVerdict(true, "same ask"));  // reaches threshold (3)

        Signal signal = signals.findAll().stream()
                .filter(s -> s.getCount() >= 3).findFirst().orElseThrow();
        assertThat(signal.getProspectIds()).hasSize(3);
        assertThat(signal.getPostedAt()).isNull();     // not announced until a prep tick runs

        PrepSummary summary = prepService.runTick();

        assertThat(summary.signals()).isEqualTo(1);
        assertThat(signals.findById(signal.getId()).orElseThrow().getPostedAt()).isNotNull();

        TeamMessage post = signalPost();
        assertThat(post.fallbackText()).contains("3 prospects");
        String body = post.blocks().toString();
        assertThat(body).contains("Alpha").contains("Beta").contains("Gamma");
        assertThat(body).contains(signal.getJiraKey());

        // A second tick must not re-announce the same signal (idempotent).
        messenger.captured.clear();
        assertThat(prepService.runTick().signals()).isZero();
    }

    private void runFeatureCall(String prospect, DedupVerdict... verdict) {
        canned.enqueue(featureCall(prospect));
        for (DedupVerdict v : verdict) {
            canned.enqueue(v);
        }
        UUID runId = runService.createPending(RunSource.WEBHOOK, null, null, UUID.randomUUID().toString(),
                "gs://b/" + prospect + ".txt", null).getId();
        runService.execute(runId);
    }

    private TeamMessage signalPost() {
        return messenger.captured.stream()
                .filter(m -> m.fallbackText().startsWith("Cross-prospect signal"))
                .reduce((first, second) -> second).orElseThrow();
    }

    private CallAnalysis featureCall(String prospect) {
        return new CallAnalysis(prospect, CallType.DISCOVERY, List.of(), List.of("audit"),
                List.of(),
                List.of(new CallAnalysis.FeatureRequest("audit log export", "export of audit logs",
                        "we need audit log export")),
                List.of(), List.of(), List.of(), DealHealth.PROMISING, "call with " + prospect);
    }

    @TestConfiguration
    static class CapturingMessengerConfig {
        @Bean
        CapturingMessenger capturingMessenger() {
            return new CapturingMessenger();
        }

        // Override the resolver so every account (incl. the webhook null-account) posts to the capture.
        @Bean
        @Primary
        TeamMessengers capturingMessengers(CapturingMessenger messenger) {
            return accountId -> messenger;
        }
    }

    static final class CapturingMessenger implements TeamMessenger {
        private final List<TeamMessage> captured = new ArrayList<>();

        @Override
        public MessageRef post(String channel, TeamMessage message) {
            captured.add(message);
            return new MessageRef(channel, "ts-" + captured.size(), "https://slack/ts-" + captured.size());
        }
    }
}
