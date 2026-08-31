package io.lolae.api.crm;

import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.prospect.domain.Deltas;
import io.lolae.api.prospect.domain.Prospect;

/** Input to the CRM summary agent: the CRM's current summary (may be blank) plus this call's material. */
public record CrmSummaryRequest(String existingSummary, CallAnalysis analysis, Prospect prospect, Deltas deltas) {
}
