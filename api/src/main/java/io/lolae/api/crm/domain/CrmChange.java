package io.lolae.api.crm.domain;

/**
 * One proposed change to a CRM record. {@code key} is the stable selector the approval endpoint uses to pick
 * which changes to apply; {@code field} is the CRM property name (null for a {@link CrmChangeKind#TASK_CREATE},
 * which writes a new object rather than a property); {@code label} is human-friendly. For a property change
 * {@code currentValue}/{@code proposedValue} hold the values written back; for a task creation {@code task}
 * carries the full draft and {@code proposedValue} is a short label for the review diff.
 */
public record CrmChange(String key, String field, String label, CrmChangeKind kind,
                        String currentValue, String proposedValue, CrmTaskDraft task) {

    public CrmChange(String key, String field, String label, CrmChangeKind kind,
                     String currentValue, String proposedValue) {
        this(key, field, label, kind, currentValue, proposedValue, null);
    }
}
