package io.lolae.api.prospect;

import io.lolae.api.common.jpa.JsonMap;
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

/** The durable unit of memory (FR-4.1): one company, its contacts, interests, stage, and health. */
@Entity
@Table(name = "prospects")
@EntityListeners(AuditingEntityListener.class)
public class Prospect {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(nullable = false)
    private String name;

    // Unique per account (see uq_prospects_account_slug); not a column-level unique constraint.
    @Column(nullable = false)
    private String slug;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "firmographics", nullable = false)
    private JsonMap firmographics = new JsonMap();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "research_sources", nullable = false)
    private List<String> researchSources = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "contacts", nullable = false)
    private List<Contact> contacts = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "feature_interests", nullable = false)
    private List<FeatureInterest> featureInterests = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "topics", nullable = false)
    private List<String> topics = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "domains", nullable = false)
    private List<String> domains = new ArrayList<>();

    @Column(name = "stage")
    private String stage;

    @Column(name = "deal_health")
    private String dealHealth;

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

    public Prospect setAccountId(UUID accountId) {
        this.accountId = accountId;
        return this;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public Prospect setCreatedByUserId(UUID createdByUserId) {
        this.createdByUserId = createdByUserId;
        return this;
    }

    public String getName() {
        return name;
    }

    public Prospect setName(String name) {
        this.name = name;
        return this;
    }

    public String getSlug() {
        return slug;
    }

    public Prospect setSlug(String slug) {
        this.slug = slug;
        return this;
    }

    public JsonMap getFirmographics() {
        return firmographics;
    }

    public Prospect setFirmographics(JsonMap firmographics) {
        this.firmographics = firmographics;
        return this;
    }

    public List<String> getResearchSources() {
        return researchSources;
    }

    public Prospect setResearchSources(List<String> researchSources) {
        this.researchSources = researchSources;
        return this;
    }

    public List<Contact> getContacts() {
        return contacts;
    }

    public Prospect setContacts(List<Contact> contacts) {
        this.contacts = contacts;
        return this;
    }

    public List<FeatureInterest> getFeatureInterests() {
        return featureInterests;
    }

    public Prospect setFeatureInterests(List<FeatureInterest> featureInterests) {
        this.featureInterests = featureInterests;
        return this;
    }

    public List<String> getTopics() {
        return topics;
    }

    public Prospect setTopics(List<String> topics) {
        this.topics = topics;
        return this;
    }

    public List<String> getDomains() {
        return domains;
    }

    public Prospect setDomains(List<String> domains) {
        this.domains = domains;
        return this;
    }

    public String getStage() {
        return stage;
    }

    public Prospect setStage(String stage) {
        this.stage = stage;
        return this;
    }

    public String getDealHealth() {
        return dealHealth;
    }

    public Prospect setDealHealth(String dealHealth) {
        this.dealHealth = dealHealth;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
