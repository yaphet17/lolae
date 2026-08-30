package io.lolae.api.integration.slack;

/**
 * A resolved Slack connection's settings, handed to {@link SlackTeamMessenger}. Built per tenant from that
 * tenant's stored {@link SlackConnection} (bot token already decrypted), so the adapter stays free of
 * persistence and encryption concerns.
 */
public record SlackConfig(String botToken, String defaultChannel) {
}
