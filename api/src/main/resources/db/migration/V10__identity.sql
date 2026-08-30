-- Multi-tenant SaaS redesign — real identity model (replaces the raw GIP-uid-as-tenant scheme).
--
--  * users            — the internal identity (id). auth_provider_id is the external Identity Platform
--                       uid; it is the only place that uid lives. Everything else references users.id.
--  * accounts         — the ownership / sharing boundary. Prospects, runs and account-scoped
--                       integrations belong to an account; every user owns a personal account,
--                       provisioned on first login.
--  * account_members  — the membership join (user ⇄ account) with a role. Teammate invitations are a
--                       later phase; this table is the seam so the access model does not change when
--                       they arrive.
--
-- accounts.owner_user_id and users.default_account_id reference each other, so the owner FK is added
-- after users exists. Provisioning always inserts the user first, then its account, then back-fills
-- default_account_id, so the order is satisfiable at runtime.

CREATE TABLE IF NOT EXISTS accounts (
    id            UUID PRIMARY KEY,
    name          TEXT        NOT NULL,
    owner_user_id UUID        NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    id                 UUID PRIMARY KEY,
    auth_provider_id   TEXT        NOT NULL,
    email              TEXT,
    display_name       TEXT,
    default_account_id UUID        REFERENCES accounts (id),
    created_at         TIMESTAMPTZ NOT NULL,
    updated_at         TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_auth_provider ON users (auth_provider_id);

CREATE TABLE IF NOT EXISTS account_members (
    account_id UUID        NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users (id)    ON DELETE CASCADE,
    role       TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (account_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_account_members_user ON account_members (user_id);

ALTER TABLE accounts
    ADD CONSTRAINT fk_accounts_owner_user FOREIGN KEY (owner_user_id) REFERENCES users (id);
