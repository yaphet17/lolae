-- Cross-prospect signals (FR-6.3) become per-account: a signal aggregates the distinct prospects of one
-- account that asked for the same groomed ticket, and is announced to that account's Slack. Two accounts
-- that happen to share a ticket key (e.g. both file "PROJ-1" in their own Jira, or the log/simulated
-- tracker mints the same key) get separate signals instead of one cross-account aggregate.
ALTER TABLE signals ADD COLUMN IF NOT EXISTS account_id UUID;

-- Was globally unique on jira_key; make it unique per account. COALESCE folds the webhook's null-account
-- space so its redelivery still upserts one signal (matching runs/prospects).
DROP INDEX IF EXISTS idx_signals_jira_key;
CREATE UNIQUE INDEX IF NOT EXISTS idx_signals_account_jira_key
    ON signals (COALESCE(account_id::text, ''), jira_key);
CREATE INDEX IF NOT EXISTS idx_signals_account ON signals (account_id);
