package io.lolae.api.integration.jira;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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
 * One tenant's Jira Cloud connection (multi-tenant SaaS): the site, credentials, and default project the
 * Backlog agent (A4) files into. {@code ownerId} is the authenticated user (GIP uid) — the per-user
 * tenant key. The API token is encrypted at rest ({@code SecretCipher}); it is never returned to the UI.
 */
@Entity
@Table(name = "jira_connections")
@EntityListeners(AuditingEntityListener.class)
public class JiraConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private String ownerId;

    @Column(name = "base_url", nullable = false)
    private String baseUrl;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "api_token", nullable = false)
    private String apiToken;

    @Column(name = "project_key", nullable = false)
    private String projectKey;

    @Column(name = "default_issue_type", nullable = false)
    private String defaultIssueType;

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

    public JiraConnection setOwnerId(String ownerId) {
        this.ownerId = ownerId;
        return this;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public JiraConnection setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
        return this;
    }

    public String getEmail() {
        return email;
    }

    public JiraConnection setEmail(String email) {
        this.email = email;
        return this;
    }

    public String getApiToken() {
        return apiToken;
    }

    public JiraConnection setApiToken(String apiToken) {
        this.apiToken = apiToken;
        return this;
    }

    public String getProjectKey() {
        return projectKey;
    }

    public JiraConnection setProjectKey(String projectKey) {
        this.projectKey = projectKey;
        return this;
    }

    public String getDefaultIssueType() {
        return defaultIssueType;
    }

    public JiraConnection setDefaultIssueType(String defaultIssueType) {
        this.defaultIssueType = defaultIssueType;
        return this;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
