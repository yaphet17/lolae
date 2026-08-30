package io.lolae.api.integration.connection;

import io.lolae.api.common.exception.LolaeException;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.common.security.SecretCipher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The one place connections to external services are stored and read, for every connector. Non-secret
 * settings are kept as-is in {@code config}; secret settings are serialized to JSON and encrypted
 * ({@link SecretCipher}) before they touch the database, and decrypted only here — so plaintext secrets
 * never leave this seam and are never exposed to the UI. Connector-specific facades (Jira, Slack, …) map
 * their own fields onto {@link #config}/secrets and call these methods.
 */
@Service
public class ConnectionService {

    private static final TypeReference<Map<String, String>> SECRET_MAP = new TypeReference<>() {
    };

    private final ConnectionRepository connections;
    private final SecretCipher cipher;
    private final ObjectMapper objectMapper;

    public ConnectionService(ConnectionRepository connections, SecretCipher cipher, ObjectMapper objectMapper) {
        this.connections = connections;
        this.cipher = cipher;
        this.objectMapper = objectMapper;
    }

    /** Creates or replaces a USER-scoped connection (private to one member within the account). */
    @Transactional
    public Connection upsertUserConnection(UUID accountId, UUID userId, UUID actingUserId, ConnectionType type,
                                           JsonMap config, Map<String, String> secrets) {
        Connection connection = connections
                .findByAccountIdAndUserIdAndConnectorType(accountId, userId, type)
                .orElseGet(() -> new Connection()
                        .setConnectorType(type)
                        .setOwnerScope(OwnerScope.USER)
                        .setAccountId(accountId)
                        .setUserId(userId)
                        .setCreatedByUserId(actingUserId));
        return save(connection, config, secrets);
    }

    /** Creates or replaces an ACCOUNT-scoped connection (shared by the account's members). */
    @Transactional
    public Connection upsertAccountConnection(UUID accountId, UUID actingUserId, ConnectionType type,
                                              JsonMap config, Map<String, String> secrets) {
        Connection connection = connections
                .findByAccountIdAndConnectorTypeAndUserIdIsNull(accountId, type)
                .orElseGet(() -> new Connection()
                        .setConnectorType(type)
                        .setOwnerScope(OwnerScope.ACCOUNT)
                        .setAccountId(accountId)
                        .setCreatedByUserId(actingUserId));
        return save(connection, config, secrets);
    }

    private Connection save(Connection connection, JsonMap config, Map<String, String> secrets) {
        connection.setConfig(config == null ? new JsonMap() : config);
        if (secrets != null) {
            connection.setCredentials(cipher.encrypt(serialize(secrets)));
        }
        return connections.save(connection);
    }

    @Transactional(readOnly = true)
    public Optional<Connection> findUserConnection(UUID accountId, UUID userId, ConnectionType type) {
        if (accountId == null || userId == null) {
            return Optional.empty();
        }
        return connections.findByAccountIdAndUserIdAndConnectorType(accountId, userId, type);
    }

    @Transactional(readOnly = true)
    public Optional<Connection> findAccountConnection(UUID accountId, ConnectionType type) {
        if (accountId == null) {
            return Optional.empty();
        }
        return connections.findByAccountIdAndConnectorTypeAndUserIdIsNull(accountId, type);
    }

    /** Routes an inbound event to the connection whose {@code externalRef} delivered it. */
    @Transactional(readOnly = true)
    public Optional<Connection> findByExternalRef(ConnectionType type, String externalRef) {
        return externalRef == null ? Optional.empty()
                : connections.findByConnectorTypeAndExternalRef(type, externalRef);
    }

    /** Connections of {@code type} in {@code status} whose external_ref expires at or before {@code threshold}. */
    @Transactional(readOnly = true)
    public List<Connection> findDueForRenewal(ConnectionType type, String status, Instant threshold) {
        return connections
                .findByConnectorTypeAndStatusAndExternalRefExpireAtLessThanEqualOrderByExternalRefExpireAtAsc(
                        type, status, threshold);
    }

    /** Persists in-place changes to a connection (e.g. a renewed expiry); does not touch secrets. */
    @Transactional
    public Connection save(Connection connection) {
        return connections.save(connection);
    }

    @Transactional
    public void delete(Connection connection) {
        connections.delete(connection);
    }

    /** Decrypts a connection's secret settings; empty when it has none. */
    public Map<String, String> secrets(Connection connection) {
        String credentials = connection.getCredentials();
        if (credentials == null || credentials.isBlank()) {
            return Map.of();
        }
        return deserialize(cipher.decrypt(credentials));
    }

    @Transactional
    public void deleteUserConnection(UUID accountId, UUID userId, ConnectionType type) {
        connections.findByAccountIdAndUserIdAndConnectorType(accountId, userId, type)
                .ifPresent(connections::delete);
    }

    @Transactional
    public void deleteAccountConnection(UUID accountId, ConnectionType type) {
        connections.findByAccountIdAndConnectorTypeAndUserIdIsNull(accountId, type)
                .ifPresent(connections::delete);
    }

    private String serialize(Map<String, String> secrets) {
        try {
            return objectMapper.writeValueAsString(secrets);
        } catch (Throwable t) {
            throw new LolaeException("Could not serialize connection secrets");
        }
    }

    private Map<String, String> deserialize(String json) {
        try {
            return objectMapper.readValue(json, SECRET_MAP);
        } catch (Throwable t) {
            throw new LolaeException("Could not read connection secrets");
        }
    }
}
