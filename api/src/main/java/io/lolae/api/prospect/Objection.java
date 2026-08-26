package io.lolae.api.prospect;

import io.lolae.api.analysis.ObjectionType;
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

/** A prospect's objection with its current status and the runs that raised/resolved it (FR-4.1/4.2). */
@Entity
@Table(name = "objections")
@EntityListeners(AuditingEntityListener.class)
public class Objection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "prospect_id", nullable = false)
    private UUID prospectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private ObjectionType type;

    @Column(name = "quote", nullable = false)
    private String quote;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ObjectionStatus status;

    @Column(name = "raised_in_run")
    private UUID raisedInRun;

    @Column(name = "resolved_in_run")
    private UUID resolvedInRun;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public UUID getProspectId() {
        return prospectId;
    }

    public Objection setProspectId(UUID prospectId) {
        this.prospectId = prospectId;
        return this;
    }

    public ObjectionType getType() {
        return type;
    }

    public Objection setType(ObjectionType type) {
        this.type = type;
        return this;
    }

    public String getQuote() {
        return quote;
    }

    public Objection setQuote(String quote) {
        this.quote = quote;
        return this;
    }

    public ObjectionStatus getStatus() {
        return status;
    }

    public Objection setStatus(ObjectionStatus status) {
        this.status = status;
        return this;
    }

    public UUID getRaisedInRun() {
        return raisedInRun;
    }

    public Objection setRaisedInRun(UUID raisedInRun) {
        this.raisedInRun = raisedInRun;
        return this;
    }

    public UUID getResolvedInRun() {
        return resolvedInRun;
    }

    public Objection setResolvedInRun(UUID resolvedInRun) {
        this.resolvedInRun = resolvedInRun;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
