package io.lolae.api.crm.domain;

import java.time.Instant;

/**
 * A task Lolae proposes to create in the CRM (a HubSpot task engagement). Carried on a {@link CrmChange} of
 * kind {@link CrmChangeKind#TASK_CREATE} and serialized into the proposal's JSONB, so it is written only when
 * the user approves that change. {@code ownerId} is the CRM owner captured off the resolved object at propose
 * time (may be null); {@code dueAt} is the resolved due date (may be null → the CRM leaves it unset).
 */
public record CrmTaskDraft(String title, String body, Instant dueAt, Priority priority, String ownerId) {

    public enum Priority {
        LOW,
        MEDIUM,
        HIGH
    }
}
