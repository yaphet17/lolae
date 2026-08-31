package io.lolae.api.integration.slack;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.integration.connection.Connection;
import io.lolae.api.integration.connection.ConnectionService;
import io.lolae.api.integration.connection.ConnectionType;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class SlackConnectionService {

    private final ConnectionService connections;

    public SlackConnectionService(ConnectionService connections) {
        this.connections = connections;
    }

    public Connection connect(UUID accountId, UUID actingUserId, String botToken, String defaultChannel) {
        JsonMap config = new JsonMap().and("defaultChannel", defaultChannel.strip());
        return connections.upsertAccountConnection(accountId, actingUserId, ConnectionType.SLACK, config,
                Map.of("botToken", botToken.strip()));
    }

    public Optional<Connection> find(UUID accountId) {
        return connections.findAccountConnection(accountId, ConnectionType.SLACK);
    }

    public SlackConfig toConfig(Connection connection) {
        Object channel = connection.getConfig() == null ? null : connection.getConfig().get("defaultChannel");
        return new SlackConfig(connections.secrets(connection).get("botToken"),
                channel == null ? null : channel.toString());
    }

    public void disconnect(UUID accountId) {
        connections.deleteAccountConnection(accountId, ConnectionType.SLACK);
    }
}
