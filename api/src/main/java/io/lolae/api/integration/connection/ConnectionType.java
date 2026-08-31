package io.lolae.api.integration.connection;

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
