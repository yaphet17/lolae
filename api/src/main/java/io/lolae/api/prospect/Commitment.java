package io.lolae.api.prospect;

import io.lolae.api.analysis.Party;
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

/** A commitment made by either side, tracked across calls in the commitments ledger (FR-4.1). */
@Entity
@Table(name = "commitments")
@EntityListeners(AuditingEntityListener.class)
public class Commitment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "prospect_id", nullable = false)
    private UUID prospectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "made_by", nullable = false)
    private Party madeBy;

    @Column(name = "text", nullable = false)
    private String text;

    @Column(name = "due_hint")
    private String dueHint;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CommitmentStatus status;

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

    public Commitment setProspectId(UUID prospectId) {
        this.prospectId = prospectId;
        return this;
    }

    public Party getMadeBy() {
        return madeBy;
    }

    public Commitment setMadeBy(Party madeBy) {
        this.madeBy = madeBy;
        return this;
    }

    public String getText() {
        return text;
    }

    public Commitment setText(String text) {
        this.text = text;
        return this;
    }

    public String getDueHint() {
        return dueHint;
    }

    public Commitment setDueHint(String dueHint) {
        this.dueHint = dueHint;
        return this;
    }

    public CommitmentStatus getStatus() {
        return status;
    }

    public Commitment setStatus(CommitmentStatus status) {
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
