package io.lolae.api.web;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.analysis.CallType;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.analysis.ObjectionType;
import io.lolae.api.analysis.Party;
import io.lolae.api.run.RunSource;
import io.lolae.api.run.RunService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 5 read/upload API (FR-7, US-7): after a pipeline run, the prospect list, prospect detail (with
 * objection/commitment ledgers), run log, and run detail (with the ledger deep-link URLs) are served,
 * and the user-facing upload returns 202 + run id. Auth is disabled in the test profile, so these run
 * without a token; canned/log adapters mean no network.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@SpringBootTest
class ReadApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CannedLanguageModel canned;

    @Autowired
    private Storage storage;

    @Autowired
    private RunService runService;

    @Autowired
    private io.lolae.api.identity.IdentityService identity;

    private java.util.UUID accountId;
    private java.util.UUID userId;

    @BeforeEach
    void setUp() {
        canned.reset();
        Mockito.when(storage.readAllBytes(any(BlobId.class)))
                .thenReturn("transcript".getBytes(StandardCharsets.UTF_8));
        // The read endpoints resolve to the auth-disabled local-dev principal; create data under the same
        // account so the account-scoped list/detail queries return it.
        var principal = identity.resolve("local-dev", "local-dev@lolae.local", null);
        accountId = principal.accountId();
        userId = principal.userId();
    }

    @Test
    void prospectAndRunReadEndpoints() throws Exception {
        canned.enqueue(analysis());
        UUID runId = runService.createPending(RunSource.UPLOAD, accountId, userId,
                UUID.randomUUID().toString(), "gs://b/1.txt", null).getId();
        runService.execute(runId);
        UUID prospectId = runService.getWithActions(runId).getProspectId();

        mockMvc.perform(get("/v1/prospects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Northwind")));

        mockMvc.perform(get("/v1/prospects").param("q", "north"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("northwind"));

        mockMvc.perform(get("/v1/prospects/" + prospectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Northwind"))
                .andExpect(jsonPath("$.stage").value("discovery"))
                .andExpect(jsonPath("$.objections[0].type").value("SECURITY"))
                .andExpect(jsonPath("$.commitments[0].text").value("Send SOC2 report"))
                .andExpect(jsonPath("$.runs[0].id").value(runId.toString()));

        mockMvc.perform(get("/v1/runs").param("prospectId", prospectId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(runId.toString()));

        // Unscoped run log (no prospectId) — the recent-runs query path.
        mockMvc.perform(get("/v1/runs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(runId.toString())));

        // The run detail exposes the ledger deep-link URLs the UI links to (US-7).
        mockMvc.perform(get("/v1/runs/" + runId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actions.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.actions[*].url", hasItem(startsWith("log://tickets/"))));
    }

    @Test
    void uploadEndpointAccepts() throws Exception {
        mockMvc.perform(post("/v1/uploads")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Rep: hi. Prospect: we need audit export.\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.runId").exists());
    }

    private CallAnalysis analysis() {
        return new CallAnalysis("Northwind", CallType.DISCOVERY,
                List.of(new CallAnalysis.Participant("Dana", "VP Eng", Party.PROSPECT)),
                List.of("SSO"),
                List.of(),
                List.of(new CallAnalysis.FeatureRequest("SSO", "SAML SSO", "we need SSO")),
                List.of(new CallAnalysis.Objection(ObjectionType.SECURITY, "needs SSO", "we need SSO before signing")),
                List.of(new CallAnalysis.Commitment(Party.US, "Send SOC2 report", "this week", "I'll send SOC2")),
                List.of(),
                DealHealth.PROMISING, "Discovery with Northwind");
    }
}
