package io.lolae.api.integration.meet;

public enum ConnectionStatus {
    /** OAuth complete and the events subscription is active. */
    ACTIVE,
    /** Tokens stored but the subscription could not be created or renewed. */
    DEGRADED,
    /** The user disconnected; tokens cleared. */
    REVOKED
}
