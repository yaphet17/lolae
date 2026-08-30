package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.integration.meet.GoogleOAuthClient.OAuthTokens;
import io.lolae.api.integration.meet.WorkspaceEventsClient.Subscription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The per-user Google Meet connection lifecycle (US-1, US-2). Builds the OAuth consent URL, handles the
 * callback (exchange code → store the encrypted refresh token → create the Workspace Events subscription for
 * the user's meetings), renews subscriptions before expiry (FR-1.2), and disconnects. All Google calls go
 * through ports, so the whole lifecycle is testable without touching Google.
 */
@Service
public class MeetConnectionService {

    private static final Logger log = LoggerFactory.getLogger(MeetConnectionService.class);

    private final MeetConnectionRepository connections;
    private final GoogleOAuthClient oauthClient;
    private final WorkspaceEventsClient workspaceEvents;
    private final MeetCredentialProvider credentialProvider;
    private final TokenCipher tokenCipher;
    private final OAuthStateCodec stateCodec;
    private final MeetProperties properties;
    private final Clock clock;

    public MeetConnectionService(MeetConnectionRepository connections, GoogleOAuthClient oauthClient,
                                 WorkspaceEventsClient workspaceEvents, MeetCredentialProvider credentialProvider,
                                 TokenCipher tokenCipher, OAuthStateCodec stateCodec, MeetProperties properties,
                                 Clock clock) {
        this.connections = connections;
        this.oauthClient = oauthClient;
        this.workspaceEvents = workspaceEvents;
        this.credentialProvider = credentialProvider;
        this.tokenCipher = tokenCipher;
        this.stateCodec = stateCodec;
        this.properties = properties;
        this.clock = clock;
    }

    /** The Google consent URL to redirect the user to (offline access so we receive a refresh token). */
    public String authorizeUrl(String ownerId) {
        return UriComponentsBuilder.fromUriString(properties.authorizeUri())
                .queryParam("client_id", properties.oauthClientId())
                .queryParam("redirect_uri", properties.redirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", scopeParam())
                .queryParam("access_type", "offline")
                .queryParam("include_granted_scopes", "true")
                .queryParam("prompt", "consent")
                .queryParam("state", stateCodec.issue(ownerId))
                .build()
                .encode()
                .toUriString();
    }

    /**
     * OAuth 2.0 scopes are space-delimited. Split each configured entry on commas/whitespace and re-join
     * with single spaces, so the scope list works whether it binds as multiple entries or one comma string.
     */
    private String scopeParam() {
        return properties.scopes().stream()
                .flatMap(scope -> Arrays.stream(scope.split("[,\\s]+")))
                .filter(scope -> !scope.isBlank())
                .distinct()
                .collect(Collectors.joining(" "));
    }

    /**
     * Completes the OAuth callback: verify state, exchange the code, store the encrypted refresh token, and
     * create the Workspace Events subscription. A subscription failure leaves the connection {@code DEGRADED}
     * (tokens kept) rather than losing the consent.
     */
    @Transactional
    public MeetConnection handleCallback(String code, String state) {
        String ownerId = stateCodec.verify(state);
        OAuthTokens tokens = oauthClient.exchangeCode(code);

        MeetConnection connection = connections.findByOwnerId(ownerId)
                .orElseGet(() -> new MeetConnection().setOwnerId(ownerId));
        connection.setRefreshToken(tokenCipher.encrypt(tokens.refreshToken()))
                .setGoogleEmail(tokens.email());

        Instant now = Instant.now(clock);
        try {
            String targetResource = resolveTargetResource(tokens.userId());
            Subscription subscription = workspaceEvents.create(tokens.accessToken(), targetResource,
                    properties.notificationTopic(), properties.subscriptionTtl(), now);
            connection.setTargetResource(targetResource)
                    .setSubscriptionName(subscription.name())
                    .setSubscriptionExpireAt(subscription.expireTime())
                    .setStatus(ConnectionStatus.ACTIVE);
            log.info("meet connection owner={} subscription={} active", ownerId, subscription.name());
        } catch (Throwable t) {
            connection.setStatus(ConnectionStatus.DEGRADED);
            log.warn("meet connection owner={} stored but subscription create failed: {}", ownerId, t.toString());
        }
        return connections.save(connection);
    }

    @Transactional
    public void disconnect(String ownerId) {
        MeetConnection connection = connections.findByOwnerId(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("No Meet connection for user"));
        if (connection.getSubscriptionName() != null) {
            try {
                workspaceEvents.delete(credentialProvider.accessTokenFor(connection), connection.getSubscriptionName());
            } catch (Throwable t) {
                log.warn("meet connection owner={} subscription delete failed (removing anyway): {}",
                        ownerId, t.toString());
            }
        }
        connections.delete(connection);
        log.info("meet connection owner={} disconnected", ownerId);
    }

    @Transactional(readOnly = true)
    public Optional<MeetConnection> find(String ownerId) {
        return connections.findByOwnerId(ownerId);
    }

    /** Resolves the connection that owns an inbound event's subscription (event → tenant routing). */
    @Transactional(readOnly = true)
    public Optional<MeetConnection> findBySubscription(String subscriptionName) {
        return connections.findBySubscriptionName(subscriptionName);
    }

    /** Renews every active subscription within the lead time of expiring at {@code now}; returns how many. */
    @Transactional
    public int renewExpiring(Instant now) {
        Instant threshold = now.plus(properties.renewalLeadTime());
        List<MeetConnection> due = connections
                .findByStatusAndSubscriptionExpireAtLessThanEqualOrderBySubscriptionExpireAtAsc(
                        ConnectionStatus.ACTIVE, threshold);
        int renewed = 0;
        for (MeetConnection connection : due) {
            if (connection.getSubscriptionName() == null) {
                continue;
            }
            try {
                String token = credentialProvider.accessTokenFor(connection);
                Instant newExpiry = workspaceEvents.renew(
                        token, connection.getSubscriptionName(), properties.subscriptionTtl(), now);
                connection.setSubscriptionExpireAt(newExpiry);
                connections.save(connection);
                renewed++;
                log.info("meet subscription renewed owner={} expires={}", connection.getOwnerId(), newExpiry);
            } catch (Throwable t) {
                connection.setStatus(ConnectionStatus.DEGRADED);
                connections.save(connection);
                log.warn("meet subscription renewal failed owner={}: {}", connection.getOwnerId(), t.toString());
            }
        }
        return renewed;
    }

    @Transactional
    public int renewExpiring() {
        return renewExpiring(Instant.now(clock));
    }

    /**
     * The Workspace Events target for this user's Meet transcripts:
     * {@code //cloudidentity.googleapis.com/users/{id}}, where the id is the connected user's Cloud Identity
     * id — the OpenID {@code sub} claim from the token exchange (no `me` alias exists, and no extra scope or
     * call is needed since {@code openid} already yields it). Per-user, so it is derived at connect time
     * rather than configured. An explicit {@code lolae.meet.target-resource} overrides (single-tenant/
     * testing); if neither resolves, the caller degrades the connection.
     */
    private String resolveTargetResource(String userId) {
        if (userId != null && !userId.isBlank()) {
            return "//cloudidentity.googleapis.com/users/" + userId;
        }
        String configured = properties.targetResource();
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        throw new LolaeException("Could not resolve the Meet user target resource for the subscription");
    }
}
