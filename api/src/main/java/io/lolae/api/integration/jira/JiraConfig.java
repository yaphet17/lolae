package io.lolae.api.integration.jira;

public record JiraConfig(String baseUrl, String email, String apiToken, String projectKey,
                         String defaultIssueType) {
}
