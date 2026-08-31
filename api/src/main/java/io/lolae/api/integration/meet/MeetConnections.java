package io.lolae.api.integration.meet;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.integration.connection.Connection;
import io.lolae.api.integration.connection.ConnectionService;
import io.lolae.api.integration.connection.ConnectionType;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Meet connection lifecycle mapped onto the generic connection store. Meet is
 * {@link ConnectionType#MEET} — user-scoped: each member connects their own Google account. The OAuth
 * refresh token is a secret (encrypted by {@link ConnectionService}); the Google email and Workspace-Events
 * target are non-secret {@code config}; the subscription name is the connection's {@code externalRef} (so
 * inbound events route back to it) and its expiry drives renewal. This facade keeps all Meet-specific field
 * mapping in one place so the store stays connector agnostic.
 */
@Service
public class MeetConnections {

    private final ConnectionService connections;

    public MeetConnections(ConnectionService connections) {
        this.connections = connections;
    }

    /** Stores the connection after a successful OAuth + subscription create (ACTIVE). */
    public Connection saveActive(UUID accountId, UUID userId, String refreshToken, String googleEmail,
                                 String targetResource, String subscriptionName, Instant expireAt) {
        Connection connection = upsert(accountId, userId, refreshToken, googleEmail, targetResource);
        connection.setExternalRef(subscriptionName)
                .setExternalRefExpireAt(expireAt)
                .setStatus(ConnectionStatus.ACTIVE.name());
        return connections.save(connection);
    }

    /** Stores the connection when the subscription could not be created (tokens kept, DEGRADED). */
    public Connection saveDegraded(UUID accountId, UUID userId, String refreshToken, String googleEmail) {
        Connection connection = upsert(accountId, userId, refreshToken, googleEmail, null);
        connection.setStatus(ConnectionStatus.DEGRADED.name());
        return connections.save(connection);
    }

    private Connection upsert(UUID accountId, UUID userId, String refreshToken, String googleEmail,
                              String targetResource) {
        JsonMap config = new JsonMap().and("googleEmail", googleEmail).and("targetResource", targetResource);
        return connections.upsertUserConnection(accountId, userId, userId, ConnectionType.MEET, config,
                Map.of("refreshToken", refreshToken));
    }

    public Optional<Connection> find(UUID accountId, UUID userId) {
        return connections.findUserConnection(accountId, userId, ConnectionType.MEET);
    }

    /** The connection that owns an inbound event's subscription (event → owner routing). */
    public Optional<Connection> findBySubscription(String subscriptionName) {
        return connections.findByExternalRef(ConnectionType.MEET, subscriptionName);
    }

    /** Active Meet connections whose subscription expires at or before {@code threshold}. */
    public List<Connection> dueForRenewal(Instant threshold) {
        return connections.findDueForRenewal(ConnectionType.MEET, ConnectionStatus.ACTIVE.name(), threshold);
    }

    /** Persists an in-place change (renewed expiry, degraded status). */
    public Connection save(Connection connection) {
        return connections.save(connection);
    }

    public void delete(Connection connection) {
        connections.delete(connection);
    }

    public String refreshToken(Connection connection) {
        return connections.secrets(connection).get("refreshToken");
    }

    public static String googleEmail(Connection connection) {
        return string(connection, "googleEmail");
    }

    public static String targetResource(Connection connection) {
        return string(connection, "targetResource");
    }

    public static String subscriptionName(Connection connection) {
        return connection.getExternalRef();
    }

    public static ConnectionStatus status(Connection connection) {
        return connection.getStatus() == null ? null : ConnectionStatus.valueOf(connection.getStatus());
    }

    private static String string(Connection connection, String key) {
        Object value = connection.getConfig() == null ? null : connection.getConfig().get(key);
        return value == null ? null : value.toString();
    }
}
