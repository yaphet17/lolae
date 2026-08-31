package io.lolae.api.integration.meet;

import io.lolae.api.integration.connection.Connection;
import org.springframework.stereotype.Component;

@Component
public class MeetCredentialProvider {

    private final GoogleOAuthClient oauthClient;
    private final MeetConnections connections;

    public MeetCredentialProvider(GoogleOAuthClient oauthClient, MeetConnections connections) {
        this.oauthClient = oauthClient;
        this.connections = connections;
    }

    public String accessTokenFor(Connection connection) {
        return oauthClient.accessToken(connections.refreshToken(connection));
    }
}
