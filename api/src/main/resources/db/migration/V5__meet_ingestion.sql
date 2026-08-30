-- Phase 6: Google Meet ingestion (zero-touch). A Meet run is deduped on its conference-record id
-- (FR-1.6) as well as the transcript hash; a run whose prospect could not be resolved from the
-- attendee domains is held in pending-mapping (FR-1.7) with the attendee context needed for the
-- one-click resolve stored on the run. Prospects carry the email domains that resolve to them so a
-- future call from the same domain is matched automatically (US-2).
ALTER TABLE runs ADD COLUMN IF NOT EXISTS meet_conference_id TEXT;
ALTER TABLE runs ADD COLUMN IF NOT EXISTS pending_context    JSONB;

-- One run per Meet conference record; a redelivered fileGenerated event resolves to the same run.
CREATE UNIQUE INDEX IF NOT EXISTS idx_runs_meet_conference_id
    ON runs (meet_conference_id) WHERE meet_conference_id IS NOT NULL;

ALTER TABLE prospects ADD COLUMN IF NOT EXISTS domains JSONB NOT NULL DEFAULT '[]'::jsonb;
