package io.lolae.api.integration.meet;

import java.time.Instant;

/**
 * Domain-owned port for the Google OAuth token endpoint (DC-2): exchange an authorization code for tokens,
 * and mint a fresh access token from a stored refresh token. Keeps the OAuth HTTP specifics out of the
 * connection logic so the flow is testable without Google.
 */
public interface GoogleOAuthClient {

    /** Exchanges an authorization {@code code} for tokens (includes the refresh token and account email). */
    OAuthTokens exchangeCode(String code);

    /** A fresh, short-lived access token minted from a stored refresh token. */
    String accessToken(String refreshToken);

    /** {@code userId} is the OpenID {@code sub} — the user's Cloud Identity id, used for the Meet target. */
    record OAuthTokens(String accessToken, String refreshToken, String email, String userId, Instant accessExpiry) {
    }
}
