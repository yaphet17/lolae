-- One generic store for every external-service connection (Jira, Slack, and — in the next phase — Meet,
-- plus future connectors like Trello or Zoom) so adding a connector never needs a schema change.
--
-- connector_type          — JIRA | SLACK | MEET | … (the adapter family)
-- owner_scope             — ACCOUNT (shared by every account member, e.g. Slack) or USER (private to one
--                           member within the account, e.g. Jira, Meet)
-- account_id              — the owning account (always set: the access boundary)
-- user_id                 — the owning user; set only for USER-scoped connections, NULL for ACCOUNT-scoped
-- config                  — non-secret settings (base URL, project key, channel, …) as JSON
-- credentials             — secret settings (API/bot token, refresh token, …) as a JSON blob, encrypted
--                           at rest (SecretCipher) before it is stored; never returned to the UI
-- external_ref            — connector routing key (e.g. a Meet Workspace-Events subscription name), indexed
-- external_ref_expire_at  — when external_ref expires, for renewal sweeps (Meet subscriptions)
-- status                  — connector-defined lifecycle state (default ACTIVE)
--
-- Uniqueness: one ACCOUNT connection per (account, type); one USER connection per (account, user, type).

-- account_id / user_id are unenforced references (no FK), matching runs/prospects — connections are only
-- ever written for a provisioned principal, and this keeps the write path decoupled from account/user rows.
CREATE TABLE IF NOT EXISTS connections (
    id                     UUID PRIMARY KEY,
    connector_type         TEXT        NOT NULL,
    owner_scope            TEXT        NOT NULL,
    account_id             UUID        NOT NULL,
    user_id                UUID,
    status                 TEXT        NOT NULL DEFAULT 'ACTIVE',
    config                 JSONB       NOT NULL DEFAULT '{}'::jsonb,
    credentials            TEXT,
    external_ref           TEXT,
    external_ref_expire_at TIMESTAMPTZ,
    created_by_user_id     UUID,
    usage_count            BIGINT      NOT NULL DEFAULT 0,
    created_at             TIMESTAMPTZ NOT NULL,
    updated_at             TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_connections_account_type
    ON connections (account_id, connector_type) WHERE owner_scope = 'ACCOUNT';
CREATE UNIQUE INDEX IF NOT EXISTS uq_connections_account_user_type
    ON connections (account_id, user_id, connector_type) WHERE owner_scope = 'USER';
CREATE INDEX IF NOT EXISTS idx_connections_external_ref
    ON connections (external_ref) WHERE external_ref IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_connections_type_status_expiry
    ON connections (connector_type, status, external_ref_expire_at);

-- The bespoke per-integration tables are replaced by the generic store. No data is migrated (a clean
-- reset); Meet keeps its own table until it moves onto this store in the next phase.
DROP TABLE IF EXISTS jira_connections;
DROP TABLE IF EXISTS slack_connections;
