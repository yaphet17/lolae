package io.lolae.api.crm.web;

import io.lolae.api.crm.domain.CrmChange;
import io.lolae.api.crm.domain.CrmTaskDraft;

import java.time.Instant;

public record CrmChangeView(String key, String label, String kind, String currentValue, String proposedValue,
                            TaskView task) {

    static CrmChangeView from(CrmChange change) {
        return new CrmChangeView(change.key(), change.label(), change.kind().name(),
                change.currentValue(), change.proposedValue(), TaskView.from(change.task()));
    }

    /** The task detail shown on a TASK_CREATE change so the reviewer sees what will be created. */
    public record TaskView(String title, String body, Instant dueAt, String priority) {

        static TaskView from(CrmTaskDraft task) {
            if (task == null) {
                return null;
            }
            return new TaskView(task.title(), task.body(), task.dueAt(),
                    task.priority() == null ? null : task.priority().name());
        }
    }
}
