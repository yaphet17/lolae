package io.lolae.api.integration.slack;

import jakarta.validation.constraints.NotBlank;

public class SlackConnectionRequest {

    @NotBlank
    private String botToken;

    @NotBlank
    private String defaultChannel;

    public String getBotToken() {
        return botToken;
    }

    public SlackConnectionRequest setBotToken(String botToken) {
        this.botToken = botToken;
        return this;
    }

    public String getDefaultChannel() {
        return defaultChannel;
    }

    public SlackConnectionRequest setDefaultChannel(String defaultChannel) {
        this.defaultChannel = defaultChannel;
        return this;
    }
}
