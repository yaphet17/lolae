package io.lolae.api.integration.meet;

import org.springframework.stereotype.Component;

/**
 * Mints a fresh Google access token for a connection: decrypt the stored refresh token, then exchange it at
 * the OAuth endpoint. Used by the subscription renewal and (Increment 2) the Meet/Drive/Calendar fetch
 * adapters, so a connection's token is always resolved the same way and the plaintext refresh token never
 * leaves this seam.
 */
@Component
public class MeetCredentialProvider {

    private final GoogleOAuthClient oauthClient;
    private final TokenCipher tokenCipher;

    public MeetCredentialProvider(GoogleOAuthClient oauthClient, TokenCipher tokenCipher) {
        this.oauthClient = oauthClient;
        this.tokenCipher = tokenCipher;
    }

    public String accessTokenFor(MeetConnection connection) {
        return oauthClient.accessToken(tokenCipher.decrypt(connection.getRefreshToken()));
    }
}
