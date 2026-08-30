package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

/**
 * Google OAuth token-endpoint adapter (DC-2). Exchanges authorization codes and refreshes access tokens
 * over {@link RestClient}. Active only when {@code lolae.meet.provider=meet}; fails fast if the client
 * credentials are missing so a misconfigured live provider never silently no-ops.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.meet", name = "provider", havingValue = "meet")
public class GoogleOAuthClientImpl implements GoogleOAuthClient {

    private final MeetProperties properties;
    private final RestClient client;
    private final ObjectMapper objectMapper;

    public GoogleOAuthClientImpl(MeetProperties properties, ObjectMapper objectMapper) {
        require(properties.oauthClientId(), "lolae.meet.oauth-client-id");
        require(properties.oauthClientSecret(), "lolae.meet.oauth-client-secret");
        require(properties.redirectUri(), "lolae.meet.redirect-uri");
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.client = RestClient.builder().baseUrl(properties.tokenUri()).build();
    }

    @Override
    public OAuthTokens exchangeCode(String code) {
        MultiValueMap<String, String> form = baseForm();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", properties.redirectUri());
        JsonNode response = post(form);
        String refreshToken = response.path("refresh_token").asString(null);
        if (refreshToken == null) {
            throw new LolaeException("OAuth code exchange returned no refresh token");
        }
        JsonNode claims = idTokenClaims(response.path("id_token").asString(null));
        return new OAuthTokens(
                response.path("access_token").asString(null),
                refreshToken,
                claims.path("email").asString(null),
                claims.path("sub").asString(null),
                expiryFrom(response));
    }

    @Override
    public String accessToken(String refreshToken) {
        MultiValueMap<String, String> form = baseForm();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        return post(form).path("access_token").asString(null);
    }

    private MultiValueMap<String, String> baseForm() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.oauthClientId());
        form.add("client_secret", properties.oauthClientSecret());
        return form;
    }

    private JsonNode post(MultiValueMap<String, String> form) {
        JsonNode response = client.post()
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);
        if (response == null) {
            throw new LolaeException("OAuth token endpoint returned empty body");
        }
        return response;
    }

    private Instant expiryFrom(JsonNode response) {
        long expiresIn = response.path("expires_in").asLong(0);
        return expiresIn > 0 ? Instant.now().plusSeconds(expiresIn) : null;
    }

    /** The OpenID id_token claims (no signature check needed — it came directly from Google's token endpoint). */
    private JsonNode idTokenClaims(String idToken) {
        if (idToken == null || idToken.split("\\.").length < 2) {
            return objectMapper.createObjectNode();
        }
        try {
            byte[] payload = Base64.getUrlDecoder().decode(idToken.split("\\.")[1]);
            return objectMapper.readTree(new String(payload, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            return objectMapper.createObjectNode();
        }
    }

    private void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Meet provider selected but " + name + " is not set");
        }
    }
}
