package io.lolae.api.common.security;

/** Password sign-ups must have a verified email; federated providers already vouch for the address. */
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
