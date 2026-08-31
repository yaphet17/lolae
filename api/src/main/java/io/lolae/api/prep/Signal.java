package io.lolae.api.prep;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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

/** A cross-prospect signal (FR-6.3): the distinct prospects who have asked for one groomed ticket. */
@Entity
@Table(name = "signals")
@EntityListeners(AuditingEntityListener.class)
public class Signal {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id", updatable = false)
    private UUID accountId;

    @Column(name = "canonical_feature", nullable = false)
    private String canonicalFeature;

    @Column(name = "jira_key")
    private String jiraKey;

    @Column(name = "jira_url")
    private String jiraUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "prospect_ids", nullable = false)
    private List<UUID> prospectIds = new ArrayList<>();

    @Column(name = "count", nullable = false)
    private int count;

    @Column(name = "posted_at")
    private Instant postedAt;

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

    public Signal setAccountId(UUID accountId) {
        this.accountId = accountId;
        return this;
    }

    public String getCanonicalFeature() {
        return canonicalFeature;
    }

    public Signal setCanonicalFeature(String canonicalFeature) {
        this.canonicalFeature = canonicalFeature;
        return this;
    }

    public String getJiraKey() {
        return jiraKey;
    }

    public Signal setJiraKey(String jiraKey) {
        this.jiraKey = jiraKey;
        return this;
    }

    public String getJiraUrl() {
        return jiraUrl;
    }

    public Signal setJiraUrl(String jiraUrl) {
        this.jiraUrl = jiraUrl;
        return this;
    }

    public List<UUID> getProspectIds() {
        return prospectIds;
    }

    public Signal setProspectIds(List<UUID> prospectIds) {
        this.prospectIds = prospectIds;
        return this;
    }

    public int getCount() {
        return count;
    }

    public Signal setCount(int count) {
        this.count = count;
        return this;
    }

    public Instant getPostedAt() {
        return postedAt;
    }

    public Signal setPostedAt(Instant postedAt) {
        this.postedAt = postedAt;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
