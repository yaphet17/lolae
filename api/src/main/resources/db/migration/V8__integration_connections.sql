-- Phase 8 (multi-tenant SaaS): per-tenant Slack and Jira connections. Each customer connects their own
-- workspace/site (US-1); the Backlog agent (A4) files into their Jira and the Briefing/Prep agents (A5/A6)
-- post to their Slack. owner_id is the authenticated user (GIP uid) — the tenant key; one connection per
-- owner. Secrets (Slack bot token, Jira API token) are encrypted at rest before they reach these columns.

CREATE TABLE IF NOT EXISTS slack_connections (
    id              UUID PRIMARY KEY,
    owner_id        TEXT        NOT NULL,
    bot_token       TEXT        NOT NULL,
    default_channel TEXT        NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_slack_connections_owner ON slack_connections (owner_id);

CREATE TABLE IF NOT EXISTS jira_connections (
    id                 UUID PRIMARY KEY,
    owner_id           TEXT        NOT NULL,
    base_url           TEXT        NOT NULL,
    email              TEXT        NOT NULL,
    api_token          TEXT        NOT NULL,
    project_key        TEXT        NOT NULL,
    default_issue_type TEXT        NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL,
    updated_at         TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_jira_connections_owner ON jira_connections (owner_id);
