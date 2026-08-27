-- Phase 4: cross-prospect signals (FR-6.3). Each signal aggregates the distinct prospects that have
-- asked for the same groomed ticket (the A4 embedding dedup already converges recurring asks onto one
-- jira_key, so the ticket is the signal key). jira_url links the ticket from the Slack post; posted_at
-- marks a signal already announced so the Prep agent (A6) never re-posts it.
ALTER TABLE signals ADD COLUMN IF NOT EXISTS jira_url  TEXT;
ALTER TABLE signals ADD COLUMN IF NOT EXISTS posted_at TIMESTAMPTZ;

-- One signal row per ticket; recordDemand upserts against this key.
CREATE UNIQUE INDEX IF NOT EXISTS idx_signals_jira_key ON signals (jira_key);
