package io.lolae.api.common.security;

/**
 * Decides whether an Identity Platform sign-in may access the app. Native email+password sign-ups must
 * have verified their email (SRS auth requirement); federated providers (Google, etc.) already vouch for
 * the address, so they are accepted regardless of the {@code email_verified} claim.
 */
final class VerifiedEmailPolicy {

    static final String PASSWORD_PROVIDER = "password";

    private VerifiedEmailPolicy() {
    }

    static boolean accepts(boolean emailVerified, String signInProvider) {
        if (!PASSWORD_PROVIDER.equals(signInProvider)) {
            return true;
        }
        return emailVerified;
    }
}
