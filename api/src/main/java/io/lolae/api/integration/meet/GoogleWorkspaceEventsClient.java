package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Google Workspace Events adapter for the {@link WorkspaceEventsClient} port (FR-1.1/1.2). Creates, renews,
 * and deletes a user's Meet transcript subscription over {@link RestClient}, authenticated with that user's
 * access token. Active only when {@code lolae.meet.provider=meet}.
 *
 * <p>Live boundary (blocked on OAuth/Workspace verification): the subscription target-resource format for
 * "this user's meetings" and the create payload are confirmed against the Workspace Events + Meet events
 * docs at go-live; the shape here follows those docs but is unverified against a live tenant.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "meet")
public class GoogleWorkspaceEventsClient implements WorkspaceEventsClient {

    private static final String BASE_URL = "https://workspaceevents.googleapis.com/v1";
    private static final String EVENT_TYPE = "google.workspace.meet.transcript.v2.fileGenerated";
    private static final String ALREADY_EXISTS_REASON = "SUBSCRIPTION_ALREADY_EXISTS";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient client;

    public GoogleWorkspaceEventsClient() {
        this(RestClient.builder());
    }

    GoogleWorkspaceEventsClient(RestClient.Builder builder) {
        this.client = builder
                .baseUrl(BASE_URL)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public Subscription create(String accessToken, String targetResource, String topic,
                               Duration ttl, Instant now) {
        // Meet does not support payloadOptions.includeResource (Chat only); the event still carries the
        // transcript resource name, which is all the ingestion fetch needs.
        JsonNode response;
        try {
            response = client.post()
                    .uri("/subscriptions")
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "targetResource", targetResource,
                            "eventTypes", List.of(EVENT_TYPE),
                            "notificationEndpoint", Map.of("pubsubTopic", topic),
                            "ttl", ttl.toSeconds() + "s"))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (HttpClientErrorException.Conflict e) {
            String existing = existingSubscriptionName(e);
            if (existing != null) {
                throw new SubscriptionAlreadyExistsException(existing);
            }
            throw e;
        }
        if (response == null) {
            throw new LolaeException("Workspace Events create returned empty body");
        }
        // create returns a completed long-running operation wrapping the Subscription resource.
        JsonNode subscription = response.has("response") ? response.path("response") : response;
        String name = subscription.path("name").asString(null);
        if (name == null) {
            throw new LolaeException("Workspace Events create returned no subscription name");
        }
        Instant expireTime = parseInstant(subscription.path("expireTime").asString(null));
        return new Subscription(name, expireTime != null ? expireTime : now.plus(ttl));
    }

    /**
     * The existing subscription name from a 409 body, or {@code null} if this conflict is not a
     * {@code SUBSCRIPTION_ALREADY_EXISTS} we can recover from. Google reports it in
     * {@code error.details[].metadata.current_subscription}.
     */
    private String existingSubscriptionName(HttpClientErrorException conflict) {
        JsonNode body;
        try {
            body = JSON.readTree(conflict.getResponseBodyAsString());
        } catch (RuntimeException e) {
            return null;
        }
        for (JsonNode detail : body.path("error").path("details")) {
            if (ALREADY_EXISTS_REASON.equals(detail.path("reason").asString(null))) {
                String name = detail.path("metadata").path("current_subscription").asString(null);
                if (name != null && !name.isBlank()) {
                    return name;
                }
            }
        }
        return null;
    }

    private Instant parseInstant(String value) {
        try {
            return value == null || value.isBlank() ? null : Instant.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public Instant renew(String accessToken, String subscriptionName, Duration ttl, Instant now) {
        // subscriptionName is already a full resource path (subscriptions/{id}); expanding it through a
        // {var} placeholder would percent-encode its slash into %2F and 404. Keep it a literal path segment.
        client.patch()
                .uri(builder -> builder.path("/" + subscriptionName).queryParam("updateMask", "ttl").build())
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ttl", ttl.toSeconds() + "s"))
                .retrieve()
                .toBodilessEntity();
        return now.plus(ttl);
    }

    @Override
    public void delete(String accessToken, String subscriptionName) {
        // See renew: subscriptionName carries its own slash, so it must not go through a {var} placeholder.
        try {
            client.delete()
                    .uri(builder -> builder.path("/" + subscriptionName).build())
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            // Already gone — deleting a subscription that no longer exists is an idempotent no-op.
        }
    }
}
