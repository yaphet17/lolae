package io.lolae.api.run;

import io.lolae.api.common.jpa.JsonMap;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

/**
 * A single ledger entry: a pipeline step or an external side effect. The ledger is consulted before
 * every side effect so redelivery never double-posts (NFR-2); {@code simulated} marks DRY_RUN.
 */
@Entity
@Table(name = "actions")
@EntityListeners(AuditingEntityListener.class)
public class Action {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private Run run;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PipelineAgent agent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActionStatus status;

    @Column
    private String ref;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detail")
    private JsonMap detail;

    @Column(nullable = false)
    private boolean simulated;

    @Column(name = "at", nullable = false)
    private Instant at;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public UUID getId() {
        return id;
    }

    public Run getRun() {
        return run;
    }

    public Action setRun(Run run) {
        this.run = run;
        return this;
    }

    public PipelineAgent getAgent() {
        return agent;
    }

    public Action setAgent(PipelineAgent agent) {
        this.agent = agent;
        return this;
    }

    public ActionType getType() {
        return type;
    }

    public Action setType(ActionType type) {
        this.type = type;
        return this;
    }

    public ActionStatus getStatus() {
        return status;
    }

    public Action setStatus(ActionStatus status) {
        this.status = status;
        return this;
    }

    public String getRef() {
        return ref;
    }

    public Action setRef(String ref) {
        this.ref = ref;
        return this;
    }

    public JsonMap getDetail() {
        return detail;
    }

    public Action setDetail(JsonMap detail) {
        this.detail = detail;
        return this;
    }

    public boolean isSimulated() {
        return simulated;
    }

    public Action setSimulated(boolean simulated) {
        this.simulated = simulated;
        return this;
    }

    public Instant getAt() {
        return at;
    }

    public Action setAt(Instant at) {
        this.at = at;
        return this;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
