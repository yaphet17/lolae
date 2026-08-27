package io.lolae.api.integration.jira;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Jira Cloud connection settings (bound only when {@code lolae.tickets.provider=jira}). Secrets carry no
 * meaningful default — {@link JiraTicketTracker} fails fast at construction if a required field is blank,
 * so a misconfigured live provider never silently no-ops. In every other profile the provider is
 * {@code log} and these stay empty.
 */
@ConfigurationProperties(prefix = "lolae.tickets.jira")
public record JiraProperties(
        String baseUrl,
        String email,
        String apiToken,
        String projectKey,
        @DefaultValue("Task") String defaultIssueType
) {
}
