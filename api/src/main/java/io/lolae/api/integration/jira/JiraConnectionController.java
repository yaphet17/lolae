package io.lolae.api.integration.jira;

import com.google.firebase.auth.FirebaseToken;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Per-tenant Jira connection endpoints (US-1). All are user-facing (GIP-guarded); the current user (GIP
 * uid) is the tenant key. The API token is write-only — {@code status} never returns it.
 */
@RestController
@RequestMapping("/v1/integrations/jira")
public class JiraConnectionController {

    private final JiraConnectionService connections;

    public JiraConnectionController(JiraConnectionService connections) {
        this.connections = connections;
    }

    @PutMapping("/connection")
    public JiraStatus connect(@AuthenticationPrincipal FirebaseToken user,
                              @Valid @RequestBody JiraConnectionRequest request) {
        JiraConnection saved = connections.connect(ownerId(user), request.getBaseUrl(), request.getEmail(),
                request.getApiToken(), request.getProjectKey(), request.getDefaultIssueType());
        return status(saved);
    }

    @GetMapping("/status")
    public JiraStatus status(@AuthenticationPrincipal FirebaseToken user) {
        return connections.find(ownerId(user)).map(this::status)
                .orElseGet(() -> new JiraStatus(false, null, null, null));
    }

    @PostMapping("/disconnect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@AuthenticationPrincipal FirebaseToken user) {
        connections.disconnect(ownerId(user));
    }

    private JiraStatus status(JiraConnection connection) {
        return new JiraStatus(true, connection.getBaseUrl(), connection.getEmail(), connection.getProjectKey());
    }

    private String ownerId(FirebaseToken user) {
        return user != null ? user.getUid() : "local-dev";
    }

    public record JiraStatus(boolean connected, String baseUrl, String email, String projectKey) {
    }
}
