package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.identity.CurrentPrincipal;
import io.lolae.api.identity.IdentityService;
import io.lolae.api.integration.connection.Connection;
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
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The per-user Google Meet connection lifecycle (US-1, US-2) over the generic connection store. Builds the
 * OAuth consent URL, handles the callback (exchange code → store the encrypted refresh token → create the
 * Workspace Events subscription), renews subscriptions before expiry (FR-1.2), and disconnects. Meet is
 * connected per member: the OAuth {@code state} carries the caller's Identity Platform uid, which the
 * callback (no user session) resolves back to the internal account/user, so the connection is owned by that
 * member. All Google calls go through ports, so the whole lifecycle is testable without touching Google.
 */
@Service
public class MeetConnectionService {

    private static final Logger log = LoggerFactory.getLogger(MeetConnectionService.class);

    private final MeetConnections connections;
    private final IdentityService identity;
    private final GoogleOAuthClient oauthClient;
    private final WorkspaceEventsClient workspaceEvents;
    private final MeetCredentialProvider credentialProvider;
    private final OAuthStateCodec stateCodec;
    private final MeetProperties properties;
    private final Clock clock;

    public MeetConnectionService(MeetConnections connections, IdentityService identity,
                                 GoogleOAuthClient oauthClient, WorkspaceEventsClient workspaceEvents,
                                 MeetCredentialProvider credentialProvider, OAuthStateCodec stateCodec,
                                 MeetProperties properties, Clock clock) {
        this.connections = connections;
        this.identity = identity;
        this.oauthClient = oauthClient;
        this.workspaceEvents = workspaceEvents;
        this.credentialProvider = credentialProvider;
        this.stateCodec = stateCodec;
        this.properties = properties;
        this.clock = clock;
    }

    /** The Google consent URL to redirect the user to (offline access so we receive a refresh token). */
    public String authorizeUrl(String authProviderId) {
        return UriComponentsBuilder.fromUriString(properties.authorizeUri())
                .queryParam("client_id", properties.oauthClientId())
                .queryParam("redirect_uri", properties.redirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", scopeParam())
                .queryParam("access_type", "offline")
                .queryParam("include_granted_scopes", "true")
                .queryParam("prompt", "consent")
                .queryParam("state", stateCodec.issue(authProviderId))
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
     * Completes the OAuth callback: verify state, resolve the connecting member, exchange the code, store the
     * encrypted refresh token, and create the Workspace Events subscription. A subscription failure leaves
     * the connection {@code DEGRADED} (tokens kept) rather than losing the consent.
     */
    @Transactional
    public Connection handleCallback(String code, String state) {
        String authProviderId = stateCodec.verify(state);
        CurrentPrincipal owner = identity.resolve(authProviderId, null, null);
        OAuthTokens tokens = oauthClient.exchangeCode(code);

        Instant now = Instant.now(clock);
        try {
            String targetResource = resolveTargetResource(tokens.userId());
            Subscription subscription = createSubscription(tokens.accessToken(), targetResource, now);
            log.info("meet connection account={} subscription={} active", owner.accountId(), subscription.name());
            return connections.saveActive(owner.accountId(), owner.userId(), tokens.refreshToken(),
                    tokens.email(), targetResource, subscription.name(), subscription.expireTime());
        } catch (Throwable t) {
            log.warn("meet connection account={} stored but subscription create failed: {}",
                    owner.accountId(), t.toString());
            return connections.saveDegraded(owner.accountId(), owner.userId(), tokens.refreshToken(),
                    tokens.email());
        }
    }

    /**
     * Creates the user's Workspace Events subscription, recovering from the one-per-user conflict: Google allows
     * a single subscription per user, so a leftover from a prior connect (or a wiped-then-reconnected account)
     * makes {@code create} fail with {@code SUBSCRIPTION_ALREADY_EXISTS}. Delete that orphan and recreate once,
     * so the subscription is guaranteed to point at our current topic and TTL. A second conflict propagates.
     */
    private Subscription createSubscription(String accessToken, String targetResource, Instant now) {
        try {
            return workspaceEvents.create(accessToken, targetResource,
                    properties.notificationTopic(), properties.subscriptionTtl(), now);
        } catch (WorkspaceEventsClient.SubscriptionAlreadyExistsException e) {
            log.info("meet subscription {} already exists; deleting orphan and recreating", e.subscriptionName());
            workspaceEvents.delete(accessToken, e.subscriptionName());
            return workspaceEvents.create(accessToken, targetResource,
                    properties.notificationTopic(), properties.subscriptionTtl(), now);
        }
    }

    @Transactional
    public void disconnect(UUID accountId, UUID userId) {
        Connection connection = connections.find(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("No Meet connection for user"));
        String subscriptionName = MeetConnections.subscriptionName(connection);
        if (subscriptionName != null) {
            try {
                workspaceEvents.delete(credentialProvider.accessTokenFor(connection), subscriptionName);
            } catch (Throwable t) {
                log.warn("meet connection account={} subscription delete failed (removing anyway): {}",
                        accountId, t.toString());
            }
        }
        connections.delete(connection);
        log.info("meet connection account={} disconnected", accountId);
    }

    @Transactional(readOnly = true)
    public Optional<Connection> find(UUID accountId, UUID userId) {
        return connections.find(accountId, userId);
    }

    /** Resolves the connection that owns an inbound event's subscription (event → owner routing). */
    @Transactional(readOnly = true)
    public Optional<Connection> findBySubscription(String subscriptionName) {
        return connections.findBySubscription(subscriptionName);
    }

    /** Renews every active subscription within the lead time of expiring at {@code now}; returns how many. */
    @Transactional
    public int renewExpiring(Instant now) {
        Instant threshold = now.plus(properties.renewalLeadTime());
        List<Connection> due = connections.dueForRenewal(threshold);
        int renewed = 0;
        for (Connection connection : due) {
            String subscriptionName = MeetConnections.subscriptionName(connection);
            if (subscriptionName == null) {
                continue;
            }
            try {
                String token = credentialProvider.accessTokenFor(connection);
                Instant newExpiry = workspaceEvents.renew(
                        token, subscriptionName, properties.subscriptionTtl(), now);
                connection.setExternalRefExpireAt(newExpiry);
                connections.save(connection);
                renewed++;
                log.info("meet subscription renewed account={} expires={}", connection.getAccountId(), newExpiry);
            } catch (Throwable t) {
                connection.setStatus(ConnectionStatus.DEGRADED.name());
                connections.save(connection);
                log.warn("meet subscription renewal failed account={}: {}",
                        connection.getAccountId(), t.toString());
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
     * id — the OpenID {@code sub} claim from the token exchange. Per-user, so it is derived at connect time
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
