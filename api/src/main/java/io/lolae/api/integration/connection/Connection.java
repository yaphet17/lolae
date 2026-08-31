package io.lolae.api.integration.connection;

import io.lolae.api.common.jpa.JsonMap;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

/**
 * One connection to an external service, in the generic store shared by every connector. Non-secret
 * settings live in {@link #config}; secret settings live in {@link #credentials} as a JSON blob that is
 * encrypted before it is stored and never leaves {@code ConnectionService} in plaintext. {@link #accountId}
 * is always the access boundary; {@link #userId} is set only for {@link OwnerScope#USER} connections.
 */
@Entity
@Table(name = "connections")
@EntityListeners(AuditingEntityListener.class)
public class Connection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "connector_type", nullable = false)
    private ConnectionType connectorType;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_scope", nullable = false)
    private OwnerScope ownerScope;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "status", nullable = false)
    private String status = "ACTIVE";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config", nullable = false)
    private JsonMap config = new JsonMap();

    @Column(name = "credentials")
    private String credentials;

    @Column(name = "external_ref")
    private String externalRef;

    @Column(name = "external_ref_expire_at")
    private Instant externalRefExpireAt;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "usage_count", nullable = false)
    private long usageCount;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public ConnectionType getConnectorType() {
        return connectorType;
    }

    public Connection setConnectorType(ConnectionType connectorType) {
        this.connectorType = connectorType;
        return this;
    }

    public OwnerScope getOwnerScope() {
        return ownerScope;
    }

    public Connection setOwnerScope(OwnerScope ownerScope) {
        this.ownerScope = ownerScope;
        return this;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public Connection setAccountId(UUID accountId) {
        this.accountId = accountId;
        return this;
    }

    public UUID getUserId() {
        return userId;
    }

    public Connection setUserId(UUID userId) {
        this.userId = userId;
        return this;
    }

    public String getStatus() {
        return status;
    }

    public Connection setStatus(String status) {
        this.status = status;
        return this;
    }

    public JsonMap getConfig() {
        return config;
    }

    public Connection setConfig(JsonMap config) {
        this.config = config;
        return this;
    }

    public String getCredentials() {
        return credentials;
    }

    public Connection setCredentials(String credentials) {
        this.credentials = credentials;
        return this;
    }

    public String getExternalRef() {
        return externalRef;
    }

    public Connection setExternalRef(String externalRef) {
        this.externalRef = externalRef;
        return this;
    }

    public Instant getExternalRefExpireAt() {
        return externalRefExpireAt;
    }

    public Connection setExternalRefExpireAt(Instant externalRefExpireAt) {
        this.externalRefExpireAt = externalRefExpireAt;
        return this;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public Connection setCreatedByUserId(UUID createdByUserId) {
        this.createdByUserId = createdByUserId;
        return this;
    }

    public long getUsageCount() {
        return usageCount;
    }

    public Connection setUsageCount(long usageCount) {
        this.usageCount = usageCount;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
