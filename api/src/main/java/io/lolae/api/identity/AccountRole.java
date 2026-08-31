package io.lolae.api.identity;

/**
 * A user's role within an account. {@code OWNER} is the account creator (and, until teammate invitations
 * ship, the only member); {@code MEMBER} is an invited teammate. Roles are stored as strings on
 * {@code account_members.role} so adding a role never needs a schema change.
 */
public enum AccountRole {
    OWNER,
    MEMBER
}
