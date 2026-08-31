package io.lolae.api.integration.connection;

public enum ConnectionType {
    JIRA(OwnerScope.USER),
    SLACK(OwnerScope.ACCOUNT),
    MEET(OwnerScope.USER),
    // A CRM portal is one shared company system, so the whole account's runs sync into it.
    HUBSPOT(OwnerScope.ACCOUNT);

    private final OwnerScope scope;

    ConnectionType(OwnerScope scope) {
        this.scope = scope;
    }

    public OwnerScope scope() {
        return scope;
    }
}
