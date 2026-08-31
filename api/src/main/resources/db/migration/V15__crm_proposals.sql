CREATE TABLE IF NOT EXISTS crm_proposals (
    id                    UUID        PRIMARY KEY,
    account_id            UUID        NOT NULL,
    run_id                UUID        NOT NULL,
    prospect_id           UUID,
    provider              TEXT        NOT NULL,
    object_type           TEXT        NOT NULL,
    external_object_id    TEXT        NOT NULL,
    resolved_object_label TEXT,
    contact_email         TEXT,
    matched_by            TEXT        NOT NULL,
    status                TEXT        NOT NULL DEFAULT 'PROPOSED',
    changes               JSONB       NOT NULL DEFAULT '[]'::jsonb,
    created_by_user_id    UUID,
    resolved_by_user_id   UUID,
    created_at            TIMESTAMPTZ NOT NULL,
    updated_at            TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_crm_proposals_run ON crm_proposals (run_id);
CREATE INDEX IF NOT EXISTS idx_crm_proposals_account_status ON crm_proposals (account_id, status);

ALTER TABLE runs ADD COLUMN IF NOT EXISTS contact_emails JSONB;
