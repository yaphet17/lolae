package io.lolae.api.integration.slack;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Slack connection settings (bound only when {@code lolae.messenger.provider=slack}). The bot token is a
 * secret with no meaningful default — {@link SlackTeamMessenger} fails fast at construction if it is
 * blank. {@code defaultChannel} is used only when a caller posts with a blank channel.
 */
@ConfigurationProperties(prefix = "lolae.messenger.slack")
public record SlackProperties(
        String token,
        @DefaultValue("#lolae-briefings") String defaultChannel
) {
}
