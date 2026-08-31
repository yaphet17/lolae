package io.lolae.api.crm;

import io.lolae.api.ai.AiProperties;
import io.lolae.api.ai.CannedLanguageModel;
import io.lolae.api.analysis.DealHealth;
import io.lolae.api.crm.CrmActionRequest.Candidate;
import io.lolae.api.crm.CrmProvider.StageOption;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CrmActionAgentTest {

    private final CannedLanguageModel model = new CannedLanguageModel();
    private final CrmActionAgent agent = new CrmActionAgent(model, new AiProperties("canned", "gemini", Map.of()));

    @Test
    void returnsEmpty_withoutCallingModel_whenNothingToDecide() {
        CrmActionDraft draft = agent.invoke(new CrmActionRequest(
                "Lead", List.of(), DealHealth.STRONG, null, List.of()));

        assertThat(draft.lifecycleStage()).isNull();
        assertThat(draft.tasks()).isEmpty();
    }

    @Test
    void passesThroughTheModelDecision() {
        model.enqueue(new CrmActionDraft("salesqualifiedlead",
                List.of(new CrmActionDraft.Task("Send deck", null, "tomorrow", "HIGH"))));

        CrmActionDraft draft = agent.invoke(new CrmActionRequest("Lead",
                List.of(new StageOption("salesqualifiedlead", "Sales Qualified Lead", 3)),
                DealHealth.STRONG, null, List.of()));

        assertThat(draft.lifecycleStage()).isEqualTo("salesqualifiedlead");
        assertThat(draft.tasks()).singleElement()
                .satisfies(task -> assertThat(task.title()).isEqualTo("Send deck"));
    }

    @Test
    void fallsBackToCandidateTasks_whenModelReturnsNoTasksButCandidatesExist() {
        model.enqueue(new CrmActionDraft(null, List.of()));

        CrmActionDraft draft = agent.invoke(new CrmActionRequest("Lead", List.of(),
                DealHealth.AT_RISK, null, List.of(new Candidate("Send the recap email", "in 2 days"))));

        assertThat(draft.tasks()).singleElement().satisfies(task -> {
            assertThat(task.title()).isEqualTo("Send the recap email");
            assertThat(task.dueHint()).isEqualTo("in 2 days");
            assertThat(task.priority()).isEqualTo("MEDIUM");
        });
    }
}
