package io.lolae.api.integration.slack;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessenger;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;

public class SlackTeamMessenger implements TeamMessenger {

    private final SlackConfig config;
    private final RestClient client;

    public SlackTeamMessenger(SlackConfig config) {
        if (config.botToken() == null || config.botToken().isBlank()) {
            throw new IllegalStateException("Slack connection is missing its bot token");
        }
        this.config = config;
        this.client = RestClient.builder()
                .baseUrl("https://slack.com/api")
                .defaultHeader("Authorization", "Bearer " + config.botToken())
                .build();
    }

    @Override
    public MessageRef post(String channel, TeamMessage message) {
        String target = config.defaultChannel() != null && !config.defaultChannel().isBlank()
                ? config.defaultChannel()
                : channel;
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
