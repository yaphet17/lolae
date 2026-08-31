package io.lolae.api.integration.connection;

/**
 * An external service the app connects to. Each type declares its {@link OwnerScope}, so a new connector
 * (Trello, Zoom, a Slack alternative, …) is added here with no schema change. Slack is account-shared;
 * Jira and Meet are per-user.
 */
public enum ConnectionType {
    JIRA(OwnerScope.USER),
    SLACK(OwnerScope.ACCOUNT),
    MEET(OwnerScope.USER);

    private final OwnerScope scope;

    ConnectionType(OwnerScope scope) {
        this.scope = scope;
    }

    public OwnerScope scope() {
        return scope;
    }
}
