package io.lolae.api.research;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.backlog.TicketIndexStore;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectRepository;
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
 * Phase 4 acceptance (FR-3): grounded research enriches the profile — highlights plus source URLs — and
 * only sourced research is stored, so a profile carries <b>zero unsourced research claims</b> (FR-3.1/3.2).
 * A grounded answer with no sources leaves the profile untouched (FR-3.3). Canned grounded fixtures — no
 * Vertex/Search network.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class ResearchPipelineTest {

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private RunService runService;

    @Autowired
    private ProspectRepository prospects;

    @Autowired
    private TicketIndexStore index;

    @BeforeEach
    void setUp() {
        canned.reset();
        index.deleteAll();
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void groundedResearchWithSourcesEnrichesTheProfile() {
        canned.enqueue(call("Globex"));
        canned.enqueueGrounded("Globex is a Series C logistics platform; raised $80M in 2025.",
                "https://news.example/globex", "https://globex.example/about");

        UUID runId = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://b/1.txt", null).getId();
        runService.execute(runId);

        Prospect globex = prospects.findByAccountIdIsNullAndSlug("globex").orElseThrow();
        assertThat(globex.getResearchSources())
                .containsExactly("https://news.example/globex", "https://globex.example/about");
        assertThat(globex.getFirmographics().get("researchHighlights").toString())
                .contains("Series C logistics");
    }

    @Test
    void groundedAnswerWithoutSourcesLeavesZeroUnsourcedClaims() {
        canned.enqueue(call("Initech"));
        // Model produced text but no grounding sources — nothing may enter the profile (FR-3.1).
        canned.enqueueGrounded("Initech might be a software company.");

        UUID runId = runService.createPending(RunSource.WEBHOOK, null, null, hash(), "gs://b/2.txt", null).getId();
        runService.execute(runId);

        Prospect initech = prospects.findByAccountIdIsNullAndSlug("initech").orElseThrow();
        assertThat(initech.getResearchSources()).isEmpty();
        assertThat(initech.getFirmographics().get("researchHighlights")).isNull();
    }

    private CallAnalysis call(String prospect) {
        return new CallAnalysis(prospect, CallType.DISCOVERY, List.of(), List.of("logistics"),
                List.of(), List.of(), List.of(), List.of(), List.of(),
                DealHealth.PROMISING, "Discovery call with " + prospect);
    }

    private String hash() {
        return UUID.randomUUID().toString();
    }
}
