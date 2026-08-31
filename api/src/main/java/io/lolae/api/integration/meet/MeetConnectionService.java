package io.lolae.api.integration.meet;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.identity.domain.CurrentPrincipal;
import io.lolae.api.identity.service.IdentityService;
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

    // OAuth scopes are space-delimited; tolerate the list binding as multiple entries or one comma string.
    private String scopeParam() {
        return properties.scopes().stream()
                .flatMap(scope -> Arrays.stream(scope.split("[,\\s]+")))
                .filter(scope -> !scope.isBlank())
                .distinct()
                .collect(Collectors.joining(" "));
    }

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

    // Google allows one subscription per user, so a leftover from a prior connect makes create fail
    // with SUBSCRIPTION_ALREADY_EXISTS. Delete that orphan and recreate once so the subscription points
    // at our current topic and TTL; a second conflict propagates.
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

    @Transactional(readOnly = true)
    public Optional<Connection> findBySubscription(String subscriptionName) {
        return connections.findBySubscription(subscriptionName);
    }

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

    // The user's Cloud Identity id (OpenID sub) forms the per-user Workspace Events target; an explicit
    // lolae.meet.target-resource overrides for single-tenant testing.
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
