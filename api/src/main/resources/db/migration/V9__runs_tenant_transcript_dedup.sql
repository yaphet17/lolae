-- Phase 8 (multi-tenant SaaS): transcript-hash dedup (FR-1.6) becomes per-tenant. The old global UNIQUE on
-- transcript_hash would either collide two tenants' identical transcripts onto one run or reject the
-- second tenant's insert. Scope uniqueness to (tenant_id, transcript_hash); COALESCE folds the tenant-less
-- machine webhook (tenant_id NULL) into one space so webhook redelivery still dedups (NFR-2).

ALTER TABLE runs DROP CONSTRAINT IF EXISTS runs_transcript_hash_key;

CREATE UNIQUE INDEX IF NOT EXISTS idx_runs_tenant_transcript_hash
    ON runs (COALESCE(tenant_id, ''), transcript_hash);
