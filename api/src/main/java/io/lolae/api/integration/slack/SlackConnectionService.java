package io.lolae.api.integration.slack;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.integration.connection.Connection;
import io.lolae.api.integration.connection.ConnectionService;
import io.lolae.api.integration.connection.ConnectionType;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Slack connection lifecycle over the generic connection store. Slack is {@link ConnectionType#SLACK} —
 * account-scoped: one connection per account, shared by its members, so teammates post to the same
 * workspace. The bot token is a secret, encrypted at rest by {@link ConnectionService} and only ever
 * decrypted in {@link #toConfig}. This facade maps Slack's fields onto the generic store.
 */
@Service
public class SlackConnectionService {

    private final ConnectionService connections;

    public SlackConnectionService(ConnectionService connections) {
        this.connections = connections;
    }

    /** Creates or replaces the account's Slack connection, encrypting the bot token. */
    public Connection connect(UUID accountId, UUID actingUserId, String botToken, String defaultChannel) {
        JsonMap config = new JsonMap().and("defaultChannel", defaultChannel.strip());
        return connections.upsertAccountConnection(accountId, actingUserId, ConnectionType.SLACK, config,
                Map.of("botToken", botToken.strip()));
    }

    public Optional<Connection> find(UUID accountId) {
        return connections.findAccountConnection(accountId, ConnectionType.SLACK);
    }

    /** Decrypts a stored connection into the settings the adapter runs on. */
    public SlackConfig toConfig(Connection connection) {
        Object channel = connection.getConfig() == null ? null : connection.getConfig().get("defaultChannel");
        return new SlackConfig(connections.secrets(connection).get("botToken"),
                channel == null ? null : channel.toString());
    }

    public void disconnect(UUID accountId) {
        connections.deleteAccountConnection(accountId, ConnectionType.SLACK);
    }
}
