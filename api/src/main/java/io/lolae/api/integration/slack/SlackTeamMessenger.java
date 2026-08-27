package io.lolae.api.integration.slack;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessenger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;

/**
 * Slack adapter for the {@link TeamMessenger} port (FR-5.2): posts a Block Kit briefing via
 * {@code chat.postMessage}. Block Kit shape and the Slack Web API stay inside this package (DC-2). Active
 * only when {@code lolae.messenger.provider=slack}. The plain-text fallback rides along for notifications.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "slack")
public class SlackTeamMessenger implements TeamMessenger {

    private final SlackProperties properties;
    private final RestClient client;

    public SlackTeamMessenger(SlackProperties properties) {
        if (properties.token() == null || properties.token().isBlank()) {
            throw new IllegalStateException("Slack provider selected but lolae.messenger.slack.token is not set");
        }
        this.properties = properties;
        this.client = RestClient.builder()
                .baseUrl("https://slack.com/api")
                .defaultHeader("Authorization", "Bearer " + properties.token())
                .build();
    }

    @Override
    public MessageRef post(String channel, TeamMessage message) {
        String target = channel == null || channel.isBlank() ? properties.defaultChannel() : channel;
        Map<String, Object> body = new HashMap<>();
        body.put("channel", target);
        body.put("text", message.fallbackText());
        body.put("blocks", BlockKit.render(message));

        JsonNode response = client.post()
                .uri("/chat.postMessage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.path("ok").asBoolean(false)) {
            String error = response == null ? "no response" : response.path("error").asString("unknown");
            throw new LolaeException("Slack chat.postMessage failed").set("error", error);
        }
        String ts = response.path("ts").asString("");
        String postedChannel = response.path("channel").asString(target);
        return new MessageRef(postedChannel, ts, null);
    }
}
