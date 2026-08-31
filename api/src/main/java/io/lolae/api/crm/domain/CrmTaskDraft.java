package io.lolae.api.crm.domain;

import java.time.Instant;

public record CrmTaskDraft(String title, String body, Instant dueAt, Priority priority, String ownerId) {

    public enum Priority {
        LOW,
        MEDIUM,
        HIGH
    }
}
