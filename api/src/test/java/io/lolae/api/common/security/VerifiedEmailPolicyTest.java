package io.lolae.api.common.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VerifiedEmailPolicyTest {

    @Test
    void passwordSignIn_requiresVerifiedEmail() {
        assertThat(VerifiedEmailPolicy.accepts(true, "password")).isTrue();
        assertThat(VerifiedEmailPolicy.accepts(false, "password")).isFalse();
    }

    @Test
    void googleSignIn_isAcceptedEvenWhenClaimIsFalse() {
        assertThat(VerifiedEmailPolicy.accepts(false, "google.com")).isTrue();
        assertThat(VerifiedEmailPolicy.accepts(true, "google.com")).isTrue();
    }

    @Test
    void unknownProvider_isNotGatedOnVerification() {
        assertThat(VerifiedEmailPolicy.accepts(false, null)).isTrue();
    }
}
