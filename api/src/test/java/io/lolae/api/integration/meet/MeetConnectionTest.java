package io.lolae.api.integration.meet;

import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.integration.meet.GoogleOAuthClient.OAuthTokens;
import io.lolae.api.integration.meet.WorkspaceEventsClient.Subscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Increment 1 — the per-user Meet connection lifecycle (US-1, FR-1.2), exercised end-to-end against mocked
 * Google ports: OAuth callback stores an encrypted refresh token and creates a subscription; a create
 * failure degrades but keeps the connection; renewal is clock-driven; disconnect deletes the subscription;
 * refresh tokens are encrypted at rest and the OAuth state is tamper-evident.
 */
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
class MeetConnectionTest {

    @MockitoBean
    private GoogleOAuthClient oauthClient;

    @MockitoBean
    private WorkspaceEventsClient workspaceEvents;

    @Autowired
    private MeetConnectionService service;

    @Autowired
    private MeetConnectionRepository connections;

    @Autowired
    private TokenCipher tokenCipher;

    @Autowired
    private OAuthStateCodec stateCodec;

    @BeforeEach
    void clean() {
        connections.deleteAll();
        when(oauthClient.exchangeCode(any())).thenReturn(
                new OAuthTokens("access-1", "refresh-1", "rep@acme.com", "acct-123", Instant.now().plusSeconds(3600)));
        when(oauthClient.accessToken(any())).thenReturn("access-2");
    }

    @Test
    void callback_storesEncryptedRefreshToken_andCreatesSubscription() {
        Instant expiry = Instant.parse("2026-09-05T00:00:00Z");
        when(workspaceEvents.create(any(), any(), any(), any(), any()))
                .thenReturn(new Subscription("subscriptions/abc", expiry));

        MeetConnection connection = service.handleCallback("code-xyz", stateCodec.issue("owner-1"));

        assertThat(connection.getOwnerId()).isEqualTo("owner-1");
        assertThat(connection.getGoogleEmail()).isEqualTo("rep@acme.com");
        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.ACTIVE);
        assertThat(connection.getSubscriptionName()).isEqualTo("subscriptions/abc");
        assertThat(connection.getSubscriptionExpireAt()).isEqualTo(expiry);
        // Target resource is derived per-user from the Cloud Identity id, not a global config value.
        assertThat(connection.getTargetResource()).isEqualTo("//cloudidentity.googleapis.com/users/acct-123");
        // Stored encrypted, not as plaintext, but decrypts back to the original.
        assertThat(connection.getRefreshToken()).isNotEqualTo("refresh-1");
        assertThat(tokenCipher.decrypt(connection.getRefreshToken())).isEqualTo("refresh-1");
        verify(workspaceEvents).create(
                eq("access-1"), eq("//cloudidentity.googleapis.com/users/acct-123"), any(), any(), any());
    }

    @Test
    void callback_whenSubscriptionCreateFails_degradesButKeepsTokens() {
        when(workspaceEvents.create(any(), any(), any(), any(), any()))
                .thenThrow(new RuntimeException("workspace events down"));

        MeetConnection connection = service.handleCallback("code-xyz", stateCodec.issue("owner-2"));

        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.DEGRADED);
        assertThat(tokenCipher.decrypt(connection.getRefreshToken())).isEqualTo("refresh-1");
        assertThat(connection.getSubscriptionName()).isNull();
    }

    @Test
    void renewExpiring_renewsSubscriptionsNearingExpiry_leavesOthers() {
        Instant now = Instant.parse("2026-08-28T12:00:00Z");
        seed("owner-near", "subscriptions/near", now.plus(Duration.ofHours(12)));
        seed("owner-far", "subscriptions/far", now.plus(Duration.ofDays(3)));
        Instant renewedExpiry = now.plus(Duration.ofDays(7));
        when(workspaceEvents.renew(any(), any(), any(), any())).thenReturn(renewedExpiry);

        int renewed = service.renewExpiring(now);

        assertThat(renewed).isEqualTo(1);
        assertThat(connections.findByOwnerId("owner-near").orElseThrow().getSubscriptionExpireAt())
                .isEqualTo(renewedExpiry);
        assertThat(connections.findByOwnerId("owner-far").orElseThrow().getSubscriptionExpireAt())
                .isEqualTo(now.plus(Duration.ofDays(3)));
    }

    @Test
    void disconnect_deletesSubscriptionAndConnection() {
        seed("owner-x", "subscriptions/x", Instant.now().plus(Duration.ofDays(2)));

        service.disconnect("owner-x");

        assertThat(connections.findByOwnerId("owner-x")).isEmpty();
        verify(workspaceEvents).delete(eq("access-2"), eq("subscriptions/x"));
    }

    @Test
    void authorizeUrl_spaceDelimitsScopes_notCommas() {
        String url = service.authorizeUrl("owner-7");
        // OAuth scopes must be space-delimited; a comma-joined scope param is rejected as invalid_scope.
        assertThat(url).contains("scope=openid%20email%20");
        assertThat(url).doesNotContain("openid,email");
        assertThat(url).contains("meetings.space.readonly");
    }

    @Test
    void oauthState_isTamperEvident() {
        String state = stateCodec.issue("owner-9");
        assertThat(stateCodec.verify(state)).isEqualTo("owner-9");
        assertThatThrownBy(() -> stateCodec.verify(state + "x")).isInstanceOf(BadRequestException.class);
    }

    private void seed(String owner, String subscription, Instant expiry) {
        connections.save(new MeetConnection()
                .setOwnerId(owner)
                .setRefreshToken(tokenCipher.encrypt("refresh-" + owner))
                .setSubscriptionName(subscription)
                .setSubscriptionExpireAt(expiry)
                .setStatus(ConnectionStatus.ACTIVE));
    }
}
