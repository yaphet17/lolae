package io.lolae.api.mapping.web;

import java.util.UUID;

public class ResolveMappingRequest {

    private UUID prospectId;
    private String newProspectName;

    public UUID getProspectId() {
        return prospectId;
    }

    public ResolveMappingRequest setProspectId(UUID prospectId) {
        this.prospectId = prospectId;
        return this;
    }

    public String getNewProspectName() {
        return newProspectName;
    }

    public ResolveMappingRequest setNewProspectName(String newProspectName) {
        this.newProspectName = newProspectName;
        return this;
    }
}
