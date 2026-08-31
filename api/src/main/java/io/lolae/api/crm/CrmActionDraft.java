package io.lolae.api.crm;

import java.util.List;

public record CrmActionDraft(String lifecycleStage, List<Task> tasks) {

    public CrmActionDraft {
        tasks = tasks == null ? List.of() : List.copyOf(tasks);
    }

    /** A proposed task. {@code priority} is LOW/MEDIUM/HIGH; {@code dueHint} is natural-language timing. */
    public record Task(String title, String body, String dueHint, String priority) {
    }
}
