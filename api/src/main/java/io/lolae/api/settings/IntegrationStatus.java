package io.lolae.api.settings;

import java.util.List;

/**
 * Connection status for the integrations the UI reflects (US-1). "Connected" means a live provider is
 * configured for that port ({@code meet}/{@code jira}/{@code slack}); the default {@code noop}/{@code log}
 * adapters report not connected. No secrets are exposed.
 */
public record IntegrationStatus(List<Integration> integrations) {

    public record Integration(String key, String name, boolean connected) {
    }
}
