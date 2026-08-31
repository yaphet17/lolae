package io.lolae.api.crm.domain;

/**
 * One proposed change to a CRM field. {@code key} is the stable selector the approval endpoint uses to
 * pick which changes to apply; {@code field} is the CRM property name; {@code label} is human-friendly.
 */
public record CrmChange(String key, String field, String label, CrmChangeKind kind,
                        String currentValue, String proposedValue) {
}
