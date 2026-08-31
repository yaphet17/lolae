package io.lolae.api.integration.slack;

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
 * Per-account Slack connection endpoints (US-1). All are user-facing (GIP-guarded); Slack is connected once
 * per account and shared by its members. The bot token is write-only — {@code status} never returns it.
 */
@RestController
@RequestMapping("/v1/integrations/slack")
public class SlackConnectionController {

    private final SlackConnectionService connections;

    public SlackConnectionController(SlackConnectionService connections) {
        this.connections = connections;
    }

    @PutMapping("/connection")
    public SlackStatus connect(CurrentPrincipal principal, @Valid @RequestBody SlackConnectionRequest request) {
        Connection saved = connections.connect(principal.accountId(), principal.userId(),
                request.getBotToken(), request.getDefaultChannel());
        return status(saved);
    }

    @GetMapping("/status")
    public SlackStatus status(CurrentPrincipal principal) {
        return connections.find(principal.accountId()).map(this::status)
                .orElseGet(() -> new SlackStatus(false, null));
    }

    @PostMapping("/disconnect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(CurrentPrincipal principal) {
        connections.disconnect(principal.accountId());
    }

    private SlackStatus status(Connection connection) {
        Object channel = connection.getConfig() == null ? null : connection.getConfig().get("defaultChannel");
        return new SlackStatus(true, channel == null ? null : channel.toString());
    }

    public record SlackStatus(boolean connected, String defaultChannel) {
    }
}
