package io.lolae.api.integration.meet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

/**
 * One app user's Google Meet connection: their OAuth refresh token (encrypted) and the Workspace Events
 * subscription created for their meetings. {@code ownerId} is the authenticated user (GIP uid) — the
 * per-user tenant key. Meet events route back to the owning connection and the subscription is renewed
 * before {@code subscriptionExpireAt} (FR-1.2).
 */
@Entity
@Table(name = "meet_connections")
@EntityListeners(AuditingEntityListener.class)
public class MeetConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private String ownerId;

    @Column(name = "google_email")
    private String googleEmail;

    @Column(name = "refresh_token", nullable = false)
    private String refreshToken;

    @Column(name = "target_resource")
    private String targetResource;

    @Column(name = "subscription_name")
    private String subscriptionName;

    @Column(name = "subscription_expire_at")
    private Instant subscriptionExpireAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ConnectionStatus status;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public MeetConnection setOwnerId(String ownerId) {
        this.ownerId = ownerId;
        return this;
    }

    public String getGoogleEmail() {
        return googleEmail;
    }

    public MeetConnection setGoogleEmail(String googleEmail) {
        this.googleEmail = googleEmail;
        return this;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public MeetConnection setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
        return this;
    }

    public String getTargetResource() {
        return targetResource;
    }

    public MeetConnection setTargetResource(String targetResource) {
        this.targetResource = targetResource;
        return this;
    }

    public String getSubscriptionName() {
        return subscriptionName;
    }

    public MeetConnection setSubscriptionName(String subscriptionName) {
        this.subscriptionName = subscriptionName;
        return this;
    }

    public Instant getSubscriptionExpireAt() {
        return subscriptionExpireAt;
    }

    public MeetConnection setSubscriptionExpireAt(Instant subscriptionExpireAt) {
        this.subscriptionExpireAt = subscriptionExpireAt;
        return this;
    }

    public ConnectionStatus getStatus() {
        return status;
    }

    public MeetConnection setStatus(ConnectionStatus status) {
        this.status = status;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
