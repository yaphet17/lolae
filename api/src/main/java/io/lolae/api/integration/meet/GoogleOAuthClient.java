package io.lolae.api.integration.meet;

import java.time.Instant;

public interface GoogleOAuthClient {

    OAuthTokens exchangeCode(String code);

    String accessToken(String refreshToken);

    /** {@code userId} is the OpenID {@code sub} — the user's Cloud Identity id, used for the Meet target. */
    record OAuthTokens(String accessToken, String refreshToken, String email, String userId, Instant accessExpiry) {
    }
}
