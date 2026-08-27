-- Lolae's memory of the Jira tickets it has filed, keyed by an embedding of the canonical feature
-- text. The Backlog agent (A4) shortlists dedup candidates with a pgvector cosine-distance search
-- over this table before deciding to comment on an existing ticket or create a new one (FR-5.1).
-- Embeddings come through the LanguageModel port (D3), so this table is written/read with native SQL
-- (the pgvector `vector` type is not mapped by Hibernate).
CREATE TABLE ticket_embeddings (
    id            UUID PRIMARY KEY,
    jira_key      TEXT        NOT NULL,
    url           TEXT,
    feature_label TEXT        NOT NULL,
    prospect_slug TEXT,
    embedding     vector(768) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_ticket_embeddings_key ON ticket_embeddings (jira_key);
