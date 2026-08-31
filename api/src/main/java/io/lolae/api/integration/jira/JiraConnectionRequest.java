package io.lolae.api.integration.jira;

import jakarta.validation.constraints.NotBlank;

public class JiraConnectionRequest {

    @NotBlank
    private String baseUrl;

    @NotBlank
    private String email;

    @NotBlank
    private String apiToken;

    @NotBlank
    private String projectKey;

    private String defaultIssueType;

    public String getBaseUrl() {
        return baseUrl;
    }

    public JiraConnectionRequest setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
        return this;
    }

    public String getEmail() {
        return email;
    }

    public JiraConnectionRequest setEmail(String email) {
        this.email = email;
        return this;
    }

    public String getApiToken() {
        return apiToken;
    }

    public JiraConnectionRequest setApiToken(String apiToken) {
        this.apiToken = apiToken;
        return this;
    }

    public String getProjectKey() {
        return projectKey;
    }

    public JiraConnectionRequest setProjectKey(String projectKey) {
        this.projectKey = projectKey;
        return this;
    }

    public String getDefaultIssueType() {
        return defaultIssueType;
    }

    public JiraConnectionRequest setDefaultIssueType(String defaultIssueType) {
        this.defaultIssueType = defaultIssueType;
        return this;
    }
}
