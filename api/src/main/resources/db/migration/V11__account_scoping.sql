-- Scope domain data to the account (the access boundary) instead of the raw GIP-uid tenant.
--
-- account_id           — the account a run/prospect belongs to; every member of that account may read it.
--                        NULL only for the machine webhook (no user session), whose data is therefore
--                        visible to no account — the old "null tenant" space, now leak-proof.
-- created_by_user_id    — the user whose call created the row, surfaced in the UI so members see whose
--                        prospect/run it is.
--
-- tenant_id (the GIP uid) is dropped: the run's connection owner is now derived from created_by_user_id,
-- and integration connections move to the account/user-scoped generic store in the next phase.

-- runs -----------------------------------------------------------------------------------------------
ALTER TABLE runs ADD COLUMN IF NOT EXISTS account_id         UUID;
ALTER TABLE runs ADD COLUMN IF NOT EXISTS created_by_user_id UUID;

-- Dedup (FR-1.6) becomes per-account; COALESCE folds the webhook's null account into one space so its
-- redelivery still dedups (NFR-2), matching the prior per-tenant behaviour.
DROP INDEX IF EXISTS idx_runs_tenant_transcript_hash;
DROP INDEX IF EXISTS idx_runs_tenant;
ALTER TABLE runs DROP COLUMN IF EXISTS tenant_id;

CREATE UNIQUE INDEX IF NOT EXISTS idx_runs_account_transcript_hash
    ON runs (COALESCE(account_id::text, ''), transcript_hash);
CREATE INDEX IF NOT EXISTS idx_runs_account ON runs (account_id);

-- prospects ------------------------------------------------------------------------------------------
ALTER TABLE prospects ADD COLUMN IF NOT EXISTS account_id         UUID;
ALTER TABLE prospects ADD COLUMN IF NOT EXISTS created_by_user_id UUID;

DROP INDEX IF EXISTS idx_prospects_tenant;
ALTER TABLE prospects DROP COLUMN IF EXISTS tenant_id;

-- Slug was globally unique; make it unique per account so two accounts can each have a "northwind"
-- (and so name→slug resolution never crosses accounts). COALESCE keeps the webhook null-account space
-- self-consistent.
ALTER TABLE prospects DROP CONSTRAINT IF EXISTS prospects_slug_key;
CREATE UNIQUE INDEX IF NOT EXISTS uq_prospects_account_slug
    ON prospects (COALESCE(account_id::text, ''), slug);
CREATE INDEX IF NOT EXISTS idx_prospects_account ON prospects (account_id);
