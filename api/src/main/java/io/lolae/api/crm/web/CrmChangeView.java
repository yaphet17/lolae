package io.lolae.api.crm.web;

import io.lolae.api.crm.domain.CrmChange;

public record CrmChangeView(String key, String label, String kind, String currentValue, String proposedValue) {

    static CrmChangeView from(CrmChange change) {
        return new CrmChangeView(change.key(), change.label(), change.kind().name(),
                change.currentValue(), change.proposedValue());
    }
}
