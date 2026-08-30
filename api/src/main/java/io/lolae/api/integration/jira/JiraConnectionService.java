package io.lolae.api.integration.jira;

import io.lolae.api.common.security.SecretCipher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * The per-tenant Jira connection lifecycle (multi-tenant SaaS): a user saves their site, credentials, and
 * default project; the API token is encrypted at rest. {@link #toConfig} decrypts a stored connection into
 * the {@link JiraConfig} the adapter runs on, so encryption lives only at this seam.
 */
@Service
public class JiraConnectionService {

    private static final String DEFAULT_ISSUE_TYPE = "Task";

    private final JiraConnectionRepository connections;
    private final SecretCipher cipher;

    public JiraConnectionService(JiraConnectionRepository connections, SecretCipher cipher) {
        this.connections = connections;
        this.cipher = cipher;
    }

    /** Creates or replaces the caller's Jira connection, encrypting the API token. */
    @Transactional
    public JiraConnection connect(String ownerId, String baseUrl, String email, String apiToken,
                                  String projectKey, String defaultIssueType) {
        JiraConnection connection = connections.findByOwnerId(ownerId)
                .orElseGet(() -> new JiraConnection().setOwnerId(ownerId));
        connection.setBaseUrl(baseUrl.strip())
                .setEmail(email.strip())
                .setApiToken(cipher.encrypt(apiToken.strip()))
                .setProjectKey(projectKey.strip())
                .setDefaultIssueType(defaultIssueType == null || defaultIssueType.isBlank()
                        ? DEFAULT_ISSUE_TYPE : defaultIssueType.strip());
        return connections.save(connection);
    }

    @Transactional(readOnly = true)
    public Optional<JiraConnection> find(String ownerId) {
        return connections.findByOwnerId(ownerId);
    }

    /** Decrypts a stored connection into the settings the adapter runs on. */
    public JiraConfig toConfig(JiraConnection connection) {
        return new JiraConfig(connection.getBaseUrl(), connection.getEmail(),
                cipher.decrypt(connection.getApiToken()), connection.getProjectKey(),
                connection.getDefaultIssueType());
    }

    @Transactional
    public void disconnect(String ownerId) {
        connections.findByOwnerId(ownerId).ifPresent(connections::delete);
    }
}
