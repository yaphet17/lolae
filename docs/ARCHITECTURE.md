# Architecture (as built)

The system as implemented through Phase 7. This reflects the decisions that diverged from the SRS's
idealized §9.1 diagram: **Cloud SQL Postgres + pgvector instead of Firestore** (D1), a **single Cloud
Run service** rather than a separate worker (D2), and **per-user Google OAuth** for Meet rather than a
service-account model (the multi-tenant SaaS pivot).

## System

```mermaid
flowchart LR
    subgraph Sources
        MEET[Google Meet<br/>Workspace Events → transcript]
        UI[Web UI — Nuxt 4 SPA<br/>upload / paste / review]
        WH[Webhook<br/>POST /v1/transcripts]
        SCHED[Cloud Scheduler<br/>prep tick]
    end

    subgraph GCP["Google Cloud — project lolae-506710"]
        API["Cloud Run: lolae-api<br/>Spring Boot 4 · ingest + orchestrator + read API<br/>(background Pub/Sub subscriber, cpu_idle=false)"]
        PS[("Pub/Sub<br/>transcripts.received · prep.tick · meet.events")]
        subgraph Fleet["ADK agent fleet — Orchestrator A0 (deterministic)"]
            A1[A1 Analyst]
            A2[A2 Researcher]
            A3[A3 Memory]
            A4[A4 Backlog]
            A5[A5 Briefing]
            A6[A6 Prep]
        end
        DB[("Cloud SQL Postgres<br/>+ pgvector<br/>prospects · runs · signals · ticket_embeddings")]
        GCS[("Cloud Storage<br/>raw transcripts")]
        VAI[Vertex AI<br/>Gemini 2.5 Flash<br/>+ Google Search grounding]
        SM[Secret Manager]
        LOG[Cloud Logging<br/>structured per-run traces]
    end

    subgraph External["Per-customer connected tools"]
        JIRA[Jira Cloud]
        SLACK[Slack]
    end

    MEET -- Meet events --> PS
    UI --> API
    WH --> API
    SCHED --> PS
    API --> GCS
    API --> PS
    API -- per-user OAuth token --> MEET
    PS --> API
    API --> Fleet
    A1 & A2 & A4 -.-> VAI
    A2 -. Search grounding .-> VAI
    A3 --> DB
    A4 --> DB
    A4 --> JIRA
    A5 --> SLACK
    A6 --> SLACK
    A6 --> DB
    API --> LOG
    API --> SM
```

Note: A3 Memory and A5 Briefing are **deterministic** (no model call) by design — more testable, and the
briefing is a composition of facts, not a generated summary. Only A1/A2/A4 call the model (A4 only for a
conservative same/different dedup judgment).

## The pipeline (A0 orchestration)

A finished transcript drives one asynchronous run. The orchestrator is plain sequential Java — the SRS
fixes the step order, so there is no reason to spend an LLM call deciding it. Each step is isolated in
its own try/catch: **one failing agent is recorded `SKIPPED` and the run continues** (skip-and-log,
NFR-3), and every side effect consults the action ledger first so Pub/Sub redelivery never double-acts
(NFR-2).

```mermaid
sequenceDiagram
    participant Sub as RunSubscriber
    participant Orc as Orchestrator (A0)
    participant A1 as A1 Analyst
    participant A3 as A3 Memory
    participant A2 as A2 Researcher
    participant A4 as A4 Backlog
    participant A5 as A5 Briefing
    participant L as Action ledger

    Sub->>Orc: execute(run)  [MDC run= bound]
    Orc->>A1: transcript → CallAnalysis
    A1-->>L: AGENT_STEP SUCCEEDED
    Orc->>A3: merge into prospect profile (deltas)
    A3-->>L: PROFILE_WRITE SUCCEEDED
    Orc->>A2: grounded research (skips if unidentified)
    A2-->>L: AGENT_STEP SUCCEEDED
    Orc->>A4: dedup-aware Jira grooming
    A4-->>L: JIRA_CREATE / JIRA_UPDATE (checks ledger first)
    Orc->>A5: compose + post one briefing
    A5-->>L: SLACK_POST SUCCEEDED (once per run)
    Note over Orc,A5: any step throwing → SKIPPED + logged;<br/>briefing reports "what could not be done"
```

## Ports and adapters (SRS DC-2/DC-3)

Business logic and agents depend only on domain-owned interfaces; vendor SDK types never leave
`integration/*`. Adapters are selected per environment with `@ConditionalOnProperty`.

| Port (owner) | Live adapter | Default | Notes |
|---|---|---|---|
| `LanguageModel` (`ai`) | `VertexGeminiLanguageModel` (ADK + Gen AI SDK) | `canned` | fixture queue in tests — no network |
| `TicketTracker` (`backlog`) | `JiraTicketTracker` (REST v3, no SDK) | `log` | `DRY_RUN` binds the log adapter |
| `TeamMessenger` (`messaging`) | `SlackTeamMessenger` (Block Kit, no SDK) | `log` | neutral `TeamMessage` rendered inside the adapter |
| `MeetingSource` (`ingestion`) | `GoogleMeetMeetingSource` (per-user OAuth) | `noop` | routes event → connection → tenant |

`DRY_RUN` is not a flag checked in business logic — the log adapters report `simulated()` and the
orchestrator records that on the ledger entry.

## Observability (NFR-4)

`RunTrace` binds the run (and tenant) id to the logging MDC for the whole pipeline execution and the
agent name per step, so **every** log line — orchestrator, agents, and the vendor adapters underneath —
carries `run=`. In production `GoogleCloudLoggingFormatter` emits each event as one JSON line in Cloud
Logging's native shape (`severity` + `message` + MDC fields), so the full agent reasoning chain for one
run pulls up with a single filter:

```
jsonPayload.run="<run-id>"
```

Locally and in tests the human-readable console pattern is used instead (the formatter is activated only
by the production `LOGGING_STRUCTURED_FORMAT_CONSOLE` env var).

## Data model highlights

- `prospects` — profile, `domains` (JSONB, attendee-domain resolution), ledgers, `tenant_id`.
- `runs` — status, source, `transcript_hash` (dedup, FR-1.6), `meet_conference_id` (unique), `tenant_id`,
  `pending_context` (pending-mapping queue), `call_analysis` / `deltas` (JSONB).
- `actions` — the per-run action ledger (agent, type, status, `simulated`) — idempotency + traceability.
- `signals` — cross-prospect demand counts (FR-6.3).
- `ticket_embeddings` — pgvector index for A4 dedup (native SQL, cosine distance).
- `meet_connections` — per-user OAuth (encrypted refresh token + Workspace Events subscription).

See `infra/` for the Terraform footprint and `docs/IMPLEMENTATION_PLAN.md` for the decision log.
