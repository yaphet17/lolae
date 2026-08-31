package io.lolae.api.run.domain;

import io.lolae.api.common.jpa.JsonMap;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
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

@Entity
@Table(name = "runs")
@EntityListeners(AuditingEntityListener.class)
public class Run {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "prospect_id")
    private UUID prospectId;

    @Column(name = "account_id", updatable = false)
    private UUID accountId;

    @Column(name = "created_by_user_id", updatable = false)
    private UUID createdByUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RunStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RunSource source;

    @Column(name = "transcript_hash", nullable = false, updatable = false)
    private String transcriptHash;

    @Column(name = "transcript_uri", nullable = false)
    private String transcriptUri;

    @Column(name = "occurred_at")
    private Instant occurredAt;

    @Column(name = "meet_conference_id", updatable = false)
    private String meetConferenceId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pending_context")
    private JsonMap pendingContext;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "contact_emails")
    private List<String> contactEmails = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "provided_contacts")
    private List<ProvidedContact> providedContacts = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "call_analysis")
    private JsonMap callAnalysis;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "deltas")
    private JsonMap deltas;

    @OneToMany(mappedBy = "run")
    @OrderBy("at ASC")
    private List<Action> actions = new ArrayList<>();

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

    public Run setProspectId(UUID prospectId) {
        this.prospectId = prospectId;
        return this;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public Run setAccountId(UUID accountId) {
        this.accountId = accountId;
        return this;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public Run setCreatedByUserId(UUID createdByUserId) {
        this.createdByUserId = createdByUserId;
        return this;
    }

    public RunStatus getStatus() {
        return status;
    }

    public Run setStatus(RunStatus status) {
        this.status = status;
        return this;
    }

    public RunSource getSource() {
        return source;
    }

    public Run setSource(RunSource source) {
        this.source = source;
        return this;
    }

    public String getTranscriptHash() {
        return transcriptHash;
    }

    public Run setTranscriptHash(String transcriptHash) {
        this.transcriptHash = transcriptHash;
        return this;
    }

    public String getTranscriptUri() {
        return transcriptUri;
    }

    public Run setTranscriptUri(String transcriptUri) {
        this.transcriptUri = transcriptUri;
        return this;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Run setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
        return this;
    }

    public String getMeetConferenceId() {
        return meetConferenceId;
    }

    public Run setMeetConferenceId(String meetConferenceId) {
        this.meetConferenceId = meetConferenceId;
        return this;
    }

    public JsonMap getPendingContext() {
        return pendingContext;
    }

    public Run setPendingContext(JsonMap pendingContext) {
        this.pendingContext = pendingContext;
        return this;
    }

    public List<String> getContactEmails() {
        return contactEmails == null ? List.of() : contactEmails;
    }

    public Run setContactEmails(List<String> contactEmails) {
        this.contactEmails = contactEmails;
        return this;
    }

    public List<ProvidedContact> getProvidedContacts() {
        return providedContacts == null ? List.of() : providedContacts;
    }

    public Run setProvidedContacts(List<ProvidedContact> providedContacts) {
        this.providedContacts = providedContacts;
        return this;
    }

    public JsonMap getCallAnalysis() {
        return callAnalysis;
    }

    public Run setCallAnalysis(JsonMap callAnalysis) {
        this.callAnalysis = callAnalysis;
        return this;
    }

    public JsonMap getDeltas() {
        return deltas;
    }

    public Run setDeltas(JsonMap deltas) {
        this.deltas = deltas;
        return this;
    }

    public List<Action> getActions() {
        return actions;
    }

    public Instant getOccurredAtOrCreated() {
        return occurredAt != null ? occurredAt : createdAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
