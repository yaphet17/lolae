package io.lolae.api.backlog;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.crm.CrmContext;
import io.lolae.api.prospect.domain.Prospect;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record BacklogInput(UUID accountId, UUID userId, CallAnalysis analysis, Prospect prospect,
                           Instant occurredAt, Set<String> alreadyActioned, CrmContext crm) {
}
