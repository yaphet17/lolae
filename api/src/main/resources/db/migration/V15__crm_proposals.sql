-- Phase 9: CRM (HubSpot) integration.
--
-- The CRM connection itself reuses the generic connections table (ConnectionType.HUBSPOT, ACCOUNT-scoped),
-- so it needs no schema of its own — only the two additions below.

-- After each run the CRM sync agent proposes changes (add/update the "Lolae Summary", fill empty fields)
-- but writes NOTHING to the CRM until a user approves them. Each proposal is that pending change set.
--
-- object_type           — CONTACT | COMPANY (where the summary/fills land)
-- external_object_id    — the CRM object's id (e.g. a HubSpot contact/company id)
-- resolved_object_label — a human label for the review UI ("Jane Doe — Acme Corp"), so it needs no re-fetch
-- matched_by            — EMAIL | COMPANY_DOMAIN | COMPANY_NAME (how the object was resolved)
-- changes               — the proposed changes as JSON: [{key, field, label, kind, currentValue, proposedValue}]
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

-- One proposal per run — Pub/Sub redelivery of the same run must not create a second proposal (NFR-2).
CREATE UNIQUE INDEX IF NOT EXISTS uq_crm_proposals_run ON crm_proposals (run_id);
CREATE INDEX IF NOT EXISTS idx_crm_proposals_account_status ON crm_proposals (account_id, status);

-- External attendee emails captured at Meet ingestion, so the CRM lookup keeps an email key even after the
-- run resolves (they were previously kept only inside a pending mapping's context, then dropped).
ALTER TABLE runs ADD COLUMN IF NOT EXISTS contact_emails JSONB;
