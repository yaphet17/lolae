package io.lolae.api.mapping;

import java.util.UUID;

/**
 * Resolve a pending-mapping to a prospect (FR-1.7): match an existing prospect ({@code prospectId}) or
 * create a new one ({@code newProspectName}). Exactly one is expected — validated in the service.
 */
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
