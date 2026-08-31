package io.lolae.api.integration.hubspot;

import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.crm.CrmProperties;
import io.lolae.api.integration.connection.Connection;
import io.lolae.api.integration.connection.ConnectionService;
import io.lolae.api.integration.connection.ConnectionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Maps HubSpot's single field (a Private App token) onto the generic account-scoped connection store. */
@Service
public class HubSpotConnectionService {

    private static final Logger log = LoggerFactory.getLogger(HubSpotConnectionService.class);

    private final ConnectionService connections;
    private final CrmProperties properties;

    public HubSpotConnectionService(ConnectionService connections, CrmProperties properties) {
        this.connections = connections;
        this.properties = properties;
    }

    public Connection connect(UUID accountId, UUID actingUserId, String accessToken) {
        HubSpotConfig config = new HubSpotConfig(accessToken.strip(), properties.hubspotBaseUrl(),
                properties.summaryPropertyName());
        // Validate the token and provision the "Lolae Summary" property up front, so a bad token fails the
        // connect call instead of silently no-op'ing on the first run.
        try {
            new HubSpotCrmProvider(config).ensureSummaryProperties();
        } catch (Throwable t) {
            log.warn("account={} hubspot connect rejected: {}", accountId, t.toString());
            throw new BadRequestException("Could not reach HubSpot with that access token");
        }
        return connections.upsertAccountConnection(accountId, actingUserId, ConnectionType.HUBSPOT,
                new JsonMap(), Map.of("accessToken", accessToken.strip()));
    }

    public Optional<Connection> find(UUID accountId) {
        return connections.findAccountConnection(accountId, ConnectionType.HUBSPOT);
    }

    public HubSpotConfig toConfig(Connection connection) {
        return new HubSpotConfig(connections.secrets(connection).get("accessToken"),
                properties.hubspotBaseUrl(), properties.summaryPropertyName());
    }

    public void disconnect(UUID accountId) {
        connections.deleteAccountConnection(accountId, ConnectionType.HUBSPOT);
    }
}
