package io.lolae.api.integration.meet;

/** Lifecycle of a per-user Meet connection. */
public enum ConnectionStatus {
    /** OAuth complete and a Workspace Events subscription is active — events flow. */
    ACTIVE,
    /** Tokens stored but the subscription could not be created/renewed — needs attention. */
    DEGRADED,
    /** The user disconnected; tokens cleared. */
    REVOKED
}
