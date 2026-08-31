package io.lolae.api.integration.jira;

import io.lolae.api.identity.CurrentPrincipal;
import io.lolae.api.integration.connection.Connection;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Per-user Jira connection endpoints (US-1). All are user-facing (GIP-guarded); Jira is connected per
 * member within their account. The API token is write-only — {@code status} never returns it.
 */
@RestController
@RequestMapping("/v1/integrations/jira")
public class JiraConnectionController {

    private final JiraConnectionService connections;

    public JiraConnectionController(JiraConnectionService connections) {
        this.connections = connections;
    }

    @PutMapping("/connection")
    public JiraStatus connect(CurrentPrincipal principal, @Valid @RequestBody JiraConnectionRequest request) {
        Connection saved = connections.connect(principal.accountId(), principal.userId(), request.getBaseUrl(),
                request.getEmail(), request.getApiToken(), request.getProjectKey(), request.getDefaultIssueType());
        return status(saved);
    }

    @GetMapping("/status")
    public JiraStatus status(CurrentPrincipal principal) {
        return connections.find(principal.accountId(), principal.userId()).map(this::status)
                .orElseGet(() -> new JiraStatus(false, null, null, null));
    }

    @PostMapping("/disconnect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(CurrentPrincipal principal) {
        connections.disconnect(principal.accountId(), principal.userId());
    }

    private JiraStatus status(Connection connection) {
        JiraConfig config = connections.toConfig(connection);
        return new JiraStatus(true, config.baseUrl(), config.email(), config.projectKey());
    }

    public record JiraStatus(boolean connected, String baseUrl, String email, String projectKey) {
    }
}
