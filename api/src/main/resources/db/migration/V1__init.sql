-- Lolae initial schema (SRS §7 document shapes mapped to relational + JSONB, per D1).
-- pgvector powers embedding-based dedup (FR-5.1) and cross-prospect signals (FR-6.3).
CREATE EXTENSION IF NOT EXISTS vector;

-- A prospect is the unit of persistent memory: a company plus its contacts and engagement state.
CREATE TABLE prospects (
    id                UUID PRIMARY KEY,
    name              TEXT        NOT NULL,
    slug              TEXT        NOT NULL UNIQUE,
    firmographics     JSONB       NOT NULL DEFAULT '{}'::jsonb,
    research_sources  JSONB       NOT NULL DEFAULT '[]'::jsonb,
    contacts          JSONB       NOT NULL DEFAULT '[]'::jsonb,
    feature_interests JSONB       NOT NULL DEFAULT '[]'::jsonb,
    stage             TEXT,
    deal_health       TEXT,
    embedding         vector(768),
    created_at        TIMESTAMPTZ NOT NULL,
    updated_at        TIMESTAMPTZ NOT NULL
);

-- Objections and commitments are per-prospect sub-collections in SRS §7; here, child tables.
CREATE TABLE objections (
    id              UUID PRIMARY KEY,
    prospect_id     UUID        NOT NULL REFERENCES prospects (id),
    type            TEXT        NOT NULL,
    quote           TEXT        NOT NULL,
    status          TEXT        NOT NULL,
    raised_in_run   UUID,
    resolved_in_run UUID,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_objections_prospect ON objections (prospect_id);

CREATE TABLE commitments (
    id           UUID PRIMARY KEY,
    prospect_id  UUID        NOT NULL REFERENCES prospects (id),
    made_by      TEXT        NOT NULL,
    text         TEXT        NOT NULL,
    due_hint     TEXT,
    status       TEXT        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_commitments_prospect ON commitments (prospect_id);

-- A run is one end-to-end pipeline execution triggered by one transcript.
-- transcript_hash is unique so re-POSTing the same transcript creates no second run (FR-1.6).
-- prospect_id is nullable: an unresolved run waits in pending-mapping (FR-1.7).
CREATE TABLE runs (
    id              UUID PRIMARY KEY,
    prospect_id     UUID        REFERENCES prospects (id),
    status          TEXT        NOT NULL,
    source          TEXT        NOT NULL,
    transcript_hash TEXT        NOT NULL UNIQUE,
    transcript_uri  TEXT        NOT NULL,
    occurred_at     TIMESTAMPTZ,
    call_analysis   JSONB,
    deltas          JSONB,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_runs_prospect ON runs (prospect_id);

-- The action ledger: every pipeline step and every external side effect, consulted before each
-- side effect so Pub/Sub redelivery never double-posts (NFR-2). simulated=true marks DRY_RUN.
CREATE TABLE actions (
    id         UUID PRIMARY KEY,
    run_id     UUID        NOT NULL REFERENCES runs (id),
    agent      TEXT        NOT NULL,
    type       TEXT        NOT NULL,
    status     TEXT        NOT NULL,
    ref        TEXT,
    detail     JSONB,
    simulated  BOOLEAN     NOT NULL DEFAULT FALSE,
    at         TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_actions_run ON actions (run_id);

-- Cross-prospect signals: a feature asked for across ≥N prospects (FR-6.3).
CREATE TABLE signals (
    id                UUID PRIMARY KEY,
    canonical_feature TEXT        NOT NULL,
    prospect_ids      JSONB       NOT NULL DEFAULT '[]'::jsonb,
    jira_key          TEXT,
    count             INTEGER     NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL,
    updated_at        TIMESTAMPTZ NOT NULL
);
