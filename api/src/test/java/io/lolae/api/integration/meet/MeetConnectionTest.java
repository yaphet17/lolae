package io.lolae.api.integration.meet;

import io.lolae.api.TestcontainersConfiguration;
import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.identity.CurrentPrincipal;
import io.lolae.api.identity.IdentityService;
import io.lolae.api.integration.connection.Connection;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The per-user Meet connection lifecycle (US-1, FR-1.2) over the generic connection store, exercised
 * end-to-end against mocked Google ports: the OAuth callback resolves the connecting member, stores an
 * encrypted refresh token and creates a subscription; a create failure degrades but keeps the connection;
 * renewal is clock-driven; disconnect deletes the subscription; refresh tokens are encrypted at rest and
 * the OAuth state is tamper-evident.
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
    private MeetConnections connections;

    @Autowired
    private IdentityService identity;

    @Autowired
    private OAuthStateCodec stateCodec;

    @BeforeEach
    void setUp() {
        when(oauthClient.exchangeCode(any())).thenReturn(
                new OAuthTokens("access-1", "refresh-1", "rep@acme.com", "acct-123", Instant.now().plusSeconds(3600)));
        when(oauthClient.accessToken(any())).thenReturn("access-2");
    }

    @Test
    void callback_storesEncryptedRefreshToken_andCreatesSubscription() {
        Instant expiry = Instant.parse("2026-09-05T00:00:00Z");
        when(workspaceEvents.create(any(), any(), any(), any(), any()))
                .thenReturn(new Subscription("subscriptions/abc", expiry));
        CurrentPrincipal owner = identity.resolve("owner-1", null, null);

        Connection connection = service.handleCallback("code-xyz", stateCodec.issue("owner-1"));

        assertThat(connection.getAccountId()).isEqualTo(owner.accountId());
        assertThat(connection.getUserId()).isEqualTo(owner.userId());
        assertThat(MeetConnections.googleEmail(connection)).isEqualTo("rep@acme.com");
        assertThat(MeetConnections.status(connection)).isEqualTo(ConnectionStatus.ACTIVE);
        assertThat(MeetConnections.subscriptionName(connection)).isEqualTo("subscriptions/abc");
        assertThat(connection.getExternalRefExpireAt()).isEqualTo(expiry);
        // Target resource is derived per-user from the Cloud Identity id, not a global config value.
        assertThat(MeetConnections.targetResource(connection))
                .isEqualTo("//cloudidentity.googleapis.com/users/acct-123");
        // Stored encrypted, not as plaintext, but decrypts back to the original.
        assertThat(connection.getCredentials()).isNotNull().doesNotContain("refresh-1");
        assertThat(connections.refreshToken(connection)).isEqualTo("refresh-1");
        verify(workspaceEvents).create(
                eq("access-1"), eq("//cloudidentity.googleapis.com/users/acct-123"), any(), any(), any());
    }

    @Test
    void callback_whenSubscriptionAlreadyExists_deletesOrphanAndRecreates() {
        Instant expiry = Instant.parse("2026-09-05T00:00:00Z");
        when(workspaceEvents.create(any(), any(), any(), any(), any()))
                .thenThrow(new WorkspaceEventsClient.SubscriptionAlreadyExistsException("subscriptions/orphan"))
                .thenReturn(new Subscription("subscriptions/fresh", expiry));

        Connection connection = service.handleCallback("code-xyz", stateCodec.issue("owner-3"));

        assertThat(MeetConnections.status(connection)).isEqualTo(ConnectionStatus.ACTIVE);
        assertThat(MeetConnections.subscriptionName(connection)).isEqualTo("subscriptions/fresh");
        // The orphan is deleted with the freshly exchanged access token before the retry.
        verify(workspaceEvents).delete(eq("access-1"), eq("subscriptions/orphan"));
    }

    @Test
    void callback_whenSubscriptionStillConflictsAfterDelete_degrades() {
        when(workspaceEvents.create(any(), any(), any(), any(), any()))
                .thenThrow(new WorkspaceEventsClient.SubscriptionAlreadyExistsException("subscriptions/orphan"));

        Connection connection = service.handleCallback("code-xyz", stateCodec.issue("owner-4"));

        assertThat(MeetConnections.status(connection)).isEqualTo(ConnectionStatus.DEGRADED);
        assertThat(connections.refreshToken(connection)).isEqualTo("refresh-1");
        verify(workspaceEvents).delete(eq("access-1"), eq("subscriptions/orphan"));
    }

    @Test
    void callback_whenSubscriptionCreateFails_degradesButKeepsTokens() {
        when(workspaceEvents.create(any(), any(), any(), any(), any()))
                .thenThrow(new RuntimeException("workspace events down"));

        Connection connection = service.handleCallback("code-xyz", stateCodec.issue("owner-2"));

        assertThat(MeetConnections.status(connection)).isEqualTo(ConnectionStatus.DEGRADED);
        assertThat(connections.refreshToken(connection)).isEqualTo("refresh-1");
        assertThat(MeetConnections.subscriptionName(connection)).isNull();
    }

    @Test
    void renewExpiring_renewsSubscriptionsNearingExpiry_leavesOthers() {
        Instant now = Instant.parse("2026-08-28T12:00:00Z");
        seed("subscriptions/near", now.plus(Duration.ofHours(12)));
        seed("subscriptions/far", now.plus(Duration.ofDays(3)));
        Instant renewedExpiry = now.plus(Duration.ofDays(7));
        when(workspaceEvents.renew(any(), any(), any(), any())).thenReturn(renewedExpiry);

        int renewed = service.renewExpiring(now);

        assertThat(renewed).isEqualTo(1);
        assertThat(connections.findBySubscription("subscriptions/near").orElseThrow().getExternalRefExpireAt())
                .isEqualTo(renewedExpiry);
        assertThat(connections.findBySubscription("subscriptions/far").orElseThrow().getExternalRefExpireAt())
                .isEqualTo(now.plus(Duration.ofDays(3)));
    }

    @Test
    void disconnect_deletesSubscriptionAndConnection() {
        UUID account = UUID.randomUUID();
        UUID user = UUID.randomUUID();
        connections.saveActive(account, user, "refresh-x", "rep@acme.com",
                "//cloudidentity.googleapis.com/users/x", "subscriptions/x", Instant.now().plus(Duration.ofDays(2)));

        service.disconnect(account, user);

        assertThat(connections.find(account, user)).isEmpty();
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

    private void seed(String subscription, Instant expiry) {
        connections.saveActive(UUID.randomUUID(), UUID.randomUUID(), "refresh-" + subscription, "rep@acme.com",
                "//cloudidentity.googleapis.com/users/x", subscription, expiry);
    }
}
