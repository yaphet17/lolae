package io.lolae.api.crm.domain;

import io.lolae.api.crm.CrmProvider.CrmObjectType;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A set of proposed CRM changes for one run, held for the user to approve before anything is written. */
@Entity
@Table(name = "crm_proposals")
@EntityListeners(AuditingEntityListener.class)
public class CrmProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "run_id", nullable = false, updatable = false)
    private UUID runId;

    @Column(name = "prospect_id")
    private UUID prospectId;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Enumerated(EnumType.STRING)
    @Column(name = "object_type", nullable = false)
    private CrmObjectType objectType;

    @Column(name = "external_object_id", nullable = false)
    private String externalObjectId;

    @Column(name = "resolved_object_label")
    private String resolvedObjectLabel;

    @Column(name = "contact_email")
    private String contactEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "matched_by", nullable = false)
    private MatchedBy matchedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CrmProposalStatus status = CrmProposalStatus.PROPOSED;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "changes", nullable = false)
    private List<CrmChange> changes = new ArrayList<>();

    @Column(name = "created_by_user_id", updatable = false)
    private UUID createdByUserId;

    @Column(name = "resolved_by_user_id")
    private UUID resolvedByUserId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public CrmProposal setAccountId(UUID accountId) {
        this.accountId = accountId;
        return this;
    }

    public UUID getRunId() {
        return runId;
    }

    public CrmProposal setRunId(UUID runId) {
        this.runId = runId;
        return this;
    }

    public UUID getProspectId() {
        return prospectId;
    }

    public CrmProposal setProspectId(UUID prospectId) {
        this.prospectId = prospectId;
        return this;
    }

    public String getProvider() {
        return provider;
    }

    public CrmProposal setProvider(String provider) {
        this.provider = provider;
        return this;
    }

    public CrmObjectType getObjectType() {
        return objectType;
    }

    public CrmProposal setObjectType(CrmObjectType objectType) {
        this.objectType = objectType;
        return this;
    }

    public String getExternalObjectId() {
        return externalObjectId;
    }

    public CrmProposal setExternalObjectId(String externalObjectId) {
        this.externalObjectId = externalObjectId;
        return this;
    }

    public String getResolvedObjectLabel() {
        return resolvedObjectLabel;
    }

    public CrmProposal setResolvedObjectLabel(String resolvedObjectLabel) {
        this.resolvedObjectLabel = resolvedObjectLabel;
        return this;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public CrmProposal setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
        return this;
    }

    public MatchedBy getMatchedBy() {
        return matchedBy;
    }

    public CrmProposal setMatchedBy(MatchedBy matchedBy) {
        this.matchedBy = matchedBy;
        return this;
    }

    public CrmProposalStatus getStatus() {
        return status;
    }

    public CrmProposal setStatus(CrmProposalStatus status) {
        this.status = status;
        return this;
    }

    public List<CrmChange> getChanges() {
        return changes;
    }

    public CrmProposal setChanges(List<CrmChange> changes) {
        this.changes = changes;
        return this;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public CrmProposal setCreatedByUserId(UUID createdByUserId) {
        this.createdByUserId = createdByUserId;
        return this;
    }

    public UUID getResolvedByUserId() {
        return resolvedByUserId;
    }

    public CrmProposal setResolvedByUserId(UUID resolvedByUserId) {
        this.resolvedByUserId = resolvedByUserId;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
