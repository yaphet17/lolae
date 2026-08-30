package io.lolae.api.integration.slack;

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
 * Per-tenant Slack connection endpoints (US-1). All are user-facing (GIP-guarded); the current user (GIP
 * uid) is the tenant key. The bot token is write-only — {@code status} never returns it.
 */
@RestController
@RequestMapping("/v1/integrations/slack")
public class SlackConnectionController {

    private final SlackConnectionService connections;

    public SlackConnectionController(SlackConnectionService connections) {
        this.connections = connections;
    }

    @PutMapping("/connection")
    public SlackStatus connect(@AuthenticationPrincipal FirebaseToken user,
                               @Valid @RequestBody SlackConnectionRequest request) {
        SlackConnection saved = connections.connect(ownerId(user), request.getBotToken(),
                request.getDefaultChannel());
        return status(saved);
    }

    @GetMapping("/status")
    public SlackStatus status(@AuthenticationPrincipal FirebaseToken user) {
        return connections.find(ownerId(user)).map(this::status)
                .orElseGet(() -> new SlackStatus(false, null));
    }

    @PostMapping("/disconnect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@AuthenticationPrincipal FirebaseToken user) {
        connections.disconnect(ownerId(user));
    }

    private SlackStatus status(SlackConnection connection) {
        return new SlackStatus(true, connection.getDefaultChannel());
    }

    private String ownerId(FirebaseToken user) {
        return user != null ? user.getUid() : "local-dev";
    }

    public record SlackStatus(boolean connected, String defaultChannel) {
    }
}
