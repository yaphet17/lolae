package io.lolae.api.integration.meet;

import io.lolae.api.integration.connection.Connection;
import org.springframework.stereotype.Component;

/**
 * Mints a fresh Google access token for a connection: read the stored refresh token (decrypted by the
 * connection store) and exchange it at the OAuth endpoint. Used by subscription renewal and the Meet/Drive/
 * Calendar fetch adapter, so a connection's token is always resolved the same way and the plaintext refresh
 * token never leaves this seam.
 */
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
