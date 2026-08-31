package io.lolae.api.integration.hubspot;

import jakarta.validation.constraints.NotBlank;

public class HubSpotConnectionRequest {

    @NotBlank
    private String accessToken;

    public String getAccessToken() {
        return accessToken;
    }

    public HubSpotConnectionRequest setAccessToken(String accessToken) {
        this.accessToken = accessToken;
        return this;
    }
}
