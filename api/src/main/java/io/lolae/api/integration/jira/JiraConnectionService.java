package io.lolae.api.integration.jira;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.integration.connection.Connection;
import io.lolae.api.integration.connection.ConnectionService;
import io.lolae.api.integration.connection.ConnectionType;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Jira connection lifecycle over the generic connection store. Jira is {@link ConnectionType#JIRA} —
 * user-scoped: each member connects their own site and default project (non-secret {@code config}); the API
 * token is a secret, encrypted at rest by {@link ConnectionService} and only ever decrypted in
 * {@link #toConfig}. This facade maps Jira's fields onto the generic store so the store stays connector
 * agnostic.
 */
@Service
public class JiraConnectionService {

    private static final String DEFAULT_ISSUE_TYPE = "Task";

    private final ConnectionService connections;

    public JiraConnectionService(ConnectionService connections) {
        this.connections = connections;
    }

    /** Creates or replaces the member's Jira connection, encrypting the API token. */
    public Connection connect(UUID accountId, UUID userId, String baseUrl, String email, String apiToken,
                              String projectKey, String defaultIssueType) {
        JsonMap config = new JsonMap()
                .and("baseUrl", baseUrl.strip())
                .and("email", email.strip())
                .and("projectKey", projectKey.strip())
                .and("defaultIssueType", defaultIssueType == null || defaultIssueType.isBlank()
                        ? DEFAULT_ISSUE_TYPE : defaultIssueType.strip());
        return connections.upsertUserConnection(accountId, userId, userId, ConnectionType.JIRA, config,
                Map.of("apiToken", apiToken.strip()));
    }

    public Optional<Connection> find(UUID accountId, UUID userId) {
        return connections.findUserConnection(accountId, userId, ConnectionType.JIRA);
    }

    /** Decrypts a stored connection into the settings the adapter runs on. */
    public JiraConfig toConfig(Connection connection) {
        JsonMap config = connection.getConfig();
        return new JiraConfig(
                string(config, "baseUrl"),
                string(config, "email"),
                connections.secrets(connection).get("apiToken"),
                string(config, "projectKey"),
                string(config, "defaultIssueType"));
    }

    public void disconnect(UUID accountId, UUID userId) {
        connections.deleteUserConnection(accountId, userId, ConnectionType.JIRA);
    }

    private static String string(JsonMap config, String key) {
        Object value = config == null ? null : config.get(key);
        return value == null ? null : value.toString();
    }
}
