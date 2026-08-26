-- Phase 2: cumulative topic memory per prospect, powering the "new vs. recurring topics" delta (FR-4.2).
ALTER TABLE prospects ADD COLUMN IF NOT EXISTS topics JSONB NOT NULL DEFAULT '[]'::jsonb;
