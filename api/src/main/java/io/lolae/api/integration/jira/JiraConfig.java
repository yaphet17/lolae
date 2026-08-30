package io.lolae.api.integration.jira;

/**
 * A resolved Jira connection's settings, handed to {@link JiraTicketTracker}. Built per tenant from that
 * tenant's stored {@link JiraConnection} (token already decrypted), so the adapter itself stays free of
 * persistence and encryption concerns.
 */
public record JiraConfig(String baseUrl, String email, String apiToken, String projectKey,
                         String defaultIssueType) {
}
