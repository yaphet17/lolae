-- Phase 6 (SaaS): the Meet write-path is tenant-scoped. A Meet run and the prospects it resolves/creates
-- belong to the connection's owner (the per-user tenant), so a call from one customer never resolves onto
-- another customer's prospect. tenant_id is null for the non-Meet (upload/webhook) single-tenant paths.
-- (Tenant-scoping the read APIs — prospect/run lists — is a separate follow-up.)
ALTER TABLE runs      ADD COLUMN IF NOT EXISTS tenant_id TEXT;
ALTER TABLE prospects ADD COLUMN IF NOT EXISTS tenant_id TEXT;

CREATE INDEX IF NOT EXISTS idx_prospects_tenant ON prospects (tenant_id);
CREATE INDEX IF NOT EXISTS idx_runs_tenant ON runs (tenant_id);
