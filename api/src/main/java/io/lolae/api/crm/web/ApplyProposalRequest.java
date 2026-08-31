package io.lolae.api.crm.web;

import java.util.List;

/** Which proposed changes to apply; an empty/absent list means apply all of them. */
public class ApplyProposalRequest {

    private List<String> keys;

    public List<String> getKeys() {
        return keys;
    }

    public ApplyProposalRequest setKeys(List<String> keys) {
        this.keys = keys;
        return this;
    }
}
