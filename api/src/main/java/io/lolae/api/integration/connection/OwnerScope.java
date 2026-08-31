package io.lolae.api.integration.connection;

/**
 * Who a connection belongs to. {@code ACCOUNT}-scoped connections are shared by every member of the
 * account (e.g. Slack — teammates post to the same workspace); {@code USER}-scoped connections are private
 * to one member within the account (e.g. Jira, Meet — each person connects their own).
 */
public enum OwnerScope {
    ACCOUNT,
    USER
}
