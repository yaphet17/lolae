package io.lolae.api.integration.slack;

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
 * One tenant's Slack connection (multi-tenant SaaS): the bot token and the channel the Briefing (A5) and
 * Prep (A6) agents post into. {@code ownerId} is the authenticated user (GIP uid) — the per-user tenant
 * key. The bot token is encrypted at rest ({@code SecretCipher}) and never returned to the UI.
 */
@Entity
@Table(name = "slack_connections")
@EntityListeners(AuditingEntityListener.class)
public class SlackConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private String ownerId;

    @Column(name = "bot_token", nullable = false)
    private String botToken;

    @Column(name = "default_channel", nullable = false)
    private String defaultChannel;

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

    public SlackConnection setOwnerId(String ownerId) {
        this.ownerId = ownerId;
        return this;
    }

    public String getBotToken() {
        return botToken;
    }

    public SlackConnection setBotToken(String botToken) {
        this.botToken = botToken;
        return this;
    }

    public String getDefaultChannel() {
        return defaultChannel;
    }

    public SlackConnection setDefaultChannel(String defaultChannel) {
        this.defaultChannel = defaultChannel;
        return this;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
