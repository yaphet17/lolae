package io.lolae.api.crm;

import io.lolae.api.crm.CrmProvider.CrmObject;
import io.lolae.api.crm.domain.MatchedBy;

/** The resolved CRM object a run should sync into, plus how it was matched. Internal to the CRM feature. */
public record CrmTarget(CrmObject object, MatchedBy matchedBy, String contactEmail) {
}
