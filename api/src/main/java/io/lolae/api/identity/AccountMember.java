package io.lolae.api.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Membership of a {@link User} in an {@link Account}, with the member's {@link AccountRole}. The
 * (account, user) pair is the primary key — a user appears once per account. This is the seam that
 * teammate invitations will populate; today a personal account has exactly one OWNER member.
 */
@Entity
@Table(name = "account_members")
@IdClass(AccountMember.Key.class)
@EntityListeners(AuditingEntityListener.class)
public class AccountMember {

    @Id
    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private AccountRole role;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public UUID getAccountId() {
        return accountId;
    }

    public AccountMember setAccountId(UUID accountId) {
        this.accountId = accountId;
        return this;
    }

    public UUID getUserId() {
        return userId;
    }

    public AccountMember setUserId(UUID userId) {
        this.userId = userId;
        return this;
    }

    public AccountRole getRole() {
        return role;
    }

    public AccountMember setRole(AccountRole role) {
        this.role = role;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Composite primary key for {@link AccountMember}. */
    public static class Key implements Serializable {

        private UUID accountId;
        private UUID userId;

        public Key() {
        }

        public Key(UUID accountId, UUID userId) {
            this.accountId = accountId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Key key)) {
                return false;
            }
            return Objects.equals(accountId, key.accountId) && Objects.equals(userId, key.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(accountId, userId);
        }
    }
}
