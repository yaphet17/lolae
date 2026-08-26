package io.lolae.api.ingestion;

import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.run.ActionStatus;
import io.lolae.api.run.Run;
import io.lolae.api.run.RunRepository;
import io.lolae.api.run.RunService;
import io.lolae.api.run.RunStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end ingestion → run flow (Phase 1 acceptance): a valid POST returns 202 + run_id; executing
 * the run yields the stubbed pipeline ledger; re-posting the same transcript creates no second run
 * (FR-1.6); an unauthenticated post is rejected.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class TranscriptIngestionFlowTest {

    private static final String TOKEN = "test-token";
    private static final String BODY = """
            {"content": "Rep: Thanks for the call. Prospect: We'd like SSO before signing."}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RunRepository runs;

    @Autowired
    private RunService runService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void validPost_returns202AndCreatesPendingRun_thenExecutionRecordsPipelineLedger() throws Exception {
        UUID runId = submit(BODY);

        Run pending = runs.findById(runId).orElseThrow();
        assertThat(pending.getStatus()).isEqualTo(RunStatus.PENDING);
        assertThat(pending.getTranscriptUri()).startsWith("gs://");

        runService.execute(runId);

        Run completed = runService.getWithActions(runId);
        assertThat(completed.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(completed.getActions()).hasSize(5);
        assertThat(completed.getActions()).allMatch(a -> a.getStatus() == ActionStatus.SUCCEEDED);
    }

    @Test
    void reposting_sameTranscript_isAcknowledgedButCreatesNoSecondRun() throws Exception {
        // Unique content so this test's dedup does not collide with other tests' transcripts.
        String body = "{\"content\": \"Repost check " + UUID.randomUUID() + "\"}";
        long before = runs.count();
        UUID first = submit(body);
        UUID second = submit(body);

        assertThat(second).isEqualTo(first);
        assertThat(runs.count()).isEqualTo(before + 1);
    }

    @Test
    void post_withoutToken_isUnauthorized() throws Exception {
        mockMvc.perform(post("/v1/transcripts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void post_blankContent_isBadRequest() throws Exception {
        mockMvc.perform(post("/v1/transcripts")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    private UUID submit(String body) throws Exception {
        String json = mockMvc.perform(post("/v1/transcripts")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.runId").exists())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(json);
        return UUID.fromString(node.get("runId").asText());
    }
}
