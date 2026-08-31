package io.lolae.api.crm;

import java.util.List;

/**
 * Structured output of the CRM action agent: the lifecycle stage to advance the record to ({@code null} when
 * the call does not justify a move), and the tasks to propose. {@code lifecycleStage} is a stage's internal
 * value; the service validates it against the allowed targets before proposing it.
 */
public record CrmActionDraft(String lifecycleStage, List<Task> tasks) {

    public CrmActionDraft {
        tasks = tasks == null ? List.of() : List.copyOf(tasks);
    }

    /** A proposed task. {@code priority} is LOW/MEDIUM/HIGH; {@code dueHint} is natural-language timing. */
    public record Task(String title, String body, String dueHint, String priority) {
    }
}
