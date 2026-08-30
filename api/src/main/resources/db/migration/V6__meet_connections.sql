-- Phase 6 (SaaS): per-user Google Meet connections. Each app user connects their own Google account via
-- OAuth (US-1); we store their refresh token (encrypted at rest) and the Workspace Events subscription
-- created for their meetings. Meet events route back to the owning connection, and the subscription is
-- renewed before expiry (FR-1.2). One active connection per owner.
CREATE TABLE IF NOT EXISTS meet_connections (
    id                     UUID PRIMARY KEY,
    owner_id               TEXT        NOT NULL,
    google_email           TEXT,
    refresh_token          TEXT        NOT NULL,
    target_resource        TEXT,
    subscription_name      TEXT,
    subscription_expire_at TIMESTAMPTZ,
    status                 TEXT        NOT NULL,
    created_at             TIMESTAMPTZ NOT NULL,
    updated_at             TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_meet_connections_owner ON meet_connections (owner_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_meet_connections_subscription
    ON meet_connections (subscription_name) WHERE subscription_name IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_meet_connections_expire ON meet_connections (subscription_expire_at);
