package io.lolae.api.settings;

import io.lolae.api.settings.IntegrationStatus.Integration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Reports which integrations are wired to a live provider (US-1). Read-only and derived from server
 * configuration — the UI reflects connection status, it does not manage it. Guarded by the Identity
 * Platform filter.
 */
@RestController
@RequestMapping("/v1/integrations")
public class IntegrationController {

    private final String meetProvider;
    private final String ticketsProvider;
    private final String messengerProvider;

    public IntegrationController(@Value("${lolae.meet.provider:noop}") String meetProvider,
                                 @Value("${lolae.tickets.provider:log}") String ticketsProvider,
                                 @Value("${lolae.messenger.provider:log}") String messengerProvider) {
        this.meetProvider = meetProvider;
        this.ticketsProvider = ticketsProvider;
        this.messengerProvider = messengerProvider;
    }

    @GetMapping("/status")
    public IntegrationStatus status() {
        return new IntegrationStatus(List.of(
                new Integration("meet", "Google Meet", "meet".equalsIgnoreCase(meetProvider)),
                new Integration("jira", "Jira", "jira".equalsIgnoreCase(ticketsProvider)),
                new Integration("slack", "Slack", "slack".equalsIgnoreCase(messengerProvider))));
    }
}
