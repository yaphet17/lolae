package io.lolae.api.backlog;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.prospect.Prospect;

import java.time.Instant;
import java.util.Set;

/**
 * Input to the Backlog agent (A4): the run owner's {@code tenantId} (which Jira the tickets are filed
 * into — null routes to the log adapter), the call analysis whose feature requests become tickets, the
 * resolved prospect (for slug/stage/contacts on the ticket body), the call date (for the "requested on
 * {date}" comment), and the feature labels already actioned in this run — so redelivery does not
 * double-file (NFR-2). {@code alreadyActioned} labels are normalized (lowercased, trimmed) by the caller.
 */
public record BacklogInput(String tenantId, CallAnalysis analysis, Prospect prospect, Instant occurredAt,
                           Set<String> alreadyActioned) {
}
