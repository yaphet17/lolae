# Architecture

Lolae takes a finished sales-call transcript and produces completed work: an updated prospect profile,
groomed Jira tickets, a Slack briefing, and proposed CRM changes. This document explains how the pieces
fit together.

## System overview

```mermaid
flowchart LR
    classDef source fill:#e0f2fe,stroke:#0284c7,color:#0c4a6e;
    classDef compute fill:#dcfce7,stroke:#16a34a,color:#14532d;
    classDef data fill:#fef3c7,stroke:#d97706,color:#78350f;
    classDef ai fill:#ede9fe,stroke:#7c3aed,color:#4c1d95;
    classDef ext fill:#f8fafc,stroke:#64748b,color:#334155;

    subgraph SRC["① Sources"]
        direction TB
        MEET[Google Meet]
        UI[Web app]
        WH[Webhook]
        SCHED[Scheduler<br/>daily prep]
    end

    subgraph BACK["② Backend · Cloud Run"]
        direction TB
        UISVC[lolae-ui<br/>web app]
        API[lolae-api<br/>ingest · API · workers]
    end

    subgraph STORE["③ Store & queue"]
        direction TB
        GCS[(Cloud Storage<br/>transcripts)]
        PS[(Pub/Sub<br/>message queue)]
        DB[(Cloud SQL<br/>Postgres + pgvector)]
    end

    subgraph FLEET["④ Agent pipeline"]
        direction TB
        A1[Analyst] --> A2[Researcher] --> A3[Memory] --> A4[Backlog] --> A5[Briefing] --> CRMS[CRM sync]
        A6[Prep · scheduled]
    end

    subgraph OUT["⑤ Connected tools"]
        direction TB
        JIRA[Jira]
        SLACK[Slack]
        HUB[HubSpot]
    end

    subgraph PLAT["Platform services"]
        direction TB
        VAI[Vertex AI<br/>Gemini 3.5 Flash]
        GIP[Identity Platform]
        SM[Secret Manager]
    end

    UI --> UISVC --> API
    WH --> API
    MEET -- events --> PS
    SCHED --> PS
    API -- OAuth --> MEET
    API --> GCS
    API --> PS
    PS --> API
    API --> A1
    A1 & A2 & A4 & CRMS -.->|model| VAI
    A3 & A4 & CRMS --> DB
    A4 --> JIRA
    A5 --> SLACK
    CRMS --> HUB
    A6 --> SLACK & DB
    API --> GIP & SM

    class MEET,UI,WH,SCHED source;
    class UISVC,API compute;
    class A1,A2,A3,A4,A5,A6,CRMS compute;
    class GCS,PS,DB data;
    class VAI,GIP,SM ai;
    class JIRA,SLACK,HUB ext;
```

**Reading the diagram:** the numbered groups trace one transcript left to right — it enters from a
**source** ①, hits the **backend** ②, is saved and queued in **storage** ③, flows through the **agent
pipeline** ④, and lands in the team's **connected tools** ⑤. Colors group by role: blue = where work
enters, green = compute (the two Cloud Run services and the agents), amber = data stores, purple =
Google Cloud platform services, grey = external SaaS. Solid arrows are data flow; dashed arrows are
model calls. The backend (`lolae-api`) and the web app (`lolae-ui`) are two separate Cloud Run services;
the backend both serves the API and runs the background workers.

## How a transcript is processed

Ingestion and processing are decoupled. When a transcript arrives, the API stores it and returns
immediately; a message on Pub/Sub triggers the processing pipeline in the background.

1. A transcript arrives from Google Meet, a web upload, or the webhook.
2. The API saves the raw transcript to Cloud Storage and records a run in the database.
3. It publishes a message to Pub/Sub and responds right away (HTTP 202 with a run id).
4. A background subscriber picks up the message and runs the agent pipeline.

```mermaid
sequenceDiagram
    participant Sub as Subscriber
    participant Orc as Orchestrator
    participant A1 as Analyst
    participant A2 as Researcher
    participant A3 as Memory
    participant A4 as Backlog
    participant A5 as Briefing
    participant CS as CRM sync

    Sub->>Orc: process run
    Orc->>A1: transcript to structured analysis
    Orc->>A2: grounded company research
    Orc->>A3: update profile and compute changes
    Orc->>A4: create or update Jira tickets
    Orc->>A5: post one Slack briefing
    Orc->>CS: resolve CRM record, propose changes
    Note over Orc,CS: if any step fails it is skipped and logged,<br/>and the run still completes
```

Two properties hold throughout:

- **Resilience.** Each step runs in isolation. If one agent fails (for example, Jira is unreachable),
  that step is skipped and recorded, the run continues, and the Slack briefing notes what could not be
  done.
- **No duplicates.** Every side effect is recorded in a per-run ledger that is checked before the action
  runs, so a redelivered message never files a second ticket or posts a second briefing.

The **CRM step never writes to HubSpot during the pipeline.** It resolves the matching CRM record and
saves a proposed set of changes. A user reviews and approves those changes in the web app, and only then
are the approved changes written.

The **Prep agent** runs on a schedule rather than per call. Cloud Scheduler publishes a daily message
that triggers prep briefs for prospects with open items, plus cross-prospect signals when the same
feature is requested by several prospects.

## What each agent does

| Agent | Uses the model? | Responsibility |
|---|---|---|
| Orchestrator | no | Runs the agents in order, passes state between them, and isolates failures. |
| Analyst | yes | Extracts structured data from the transcript; every item carries a verbatim quote. |
| Researcher | yes | Google-Search-grounded company research; only sourced facts are kept. |
| Memory | no | Merges the call into the prospect profile and computes what changed since prior calls. |
| Backlog | yes | Finds similar existing Jira tickets and comments on a match, or creates a new ticket. |
| Briefing | no | Composes and posts one Slack briefing per call. |
| CRM sync | yes | Resolves the CRM record and proposes summary, field, lifecycle, and task changes. |
| Prep | no | Posts scheduled prep briefs and cross-prospect signals. |

The model calls go to Gemini 3.5 Flash on Vertex AI. Which model a given agent uses is configurable.

## Multi-tenancy

Lolae is a multi-tenant SaaS. Users sign in with Google Identity Platform. An **account** is the
ownership and sharing boundary (a customer workspace); a **user** belongs to one or more accounts. Data
such as prospects and runs is scoped to an account, so one customer never sees another's data.

Each account connects its own external tools. Connections are stored in one place, with each tool's
secrets encrypted before they are saved and never returned to the browser:

| Tool | Scope | Notes |
|---|---|---|
| Jira | per user | API token; each rep files into their own project |
| Slack | per account | Bot token and channel, shared by the team |
| HubSpot | per account | Private App token |
| Google Meet | per user | OAuth; each rep connects their own Google account |

If an account has not connected a given tool, that step degrades gracefully instead of failing.

## Integrations are swappable

Business logic and the agents depend only on internal interfaces, one per capability:

| Capability | Interface | Current implementation |
|---|---|---|
| Language model | `LanguageModel` | Gemini on Vertex AI |
| Ticket tracker | `TicketTracker` | Jira Cloud (REST) |
| Team messenger | `TeamMessenger` | Slack (Block Kit) |
| CRM | `CrmProvider` | HubSpot (REST) |
| Meeting source | `MeetingSource` | Google Meet |

The vendor-specific code lives entirely behind these interfaces, so swapping (for example) Jira for
another tracker means adding one adapter and changing configuration, not touching the agents. The same
mechanism powers dry-run mode: it binds no-op adapters that record what would happen without making any
external call.

## Data and storage

- **Cloud SQL (Postgres).** The system of record: accounts and users, connected tools, prospect profiles
  and their objection and commitment ledgers, runs and their action ledgers, cross-prospect signals, and
  pending CRM proposals. Document-shaped data (call analysis, computed changes, firmographics) is stored
  in JSON columns.
- **pgvector.** A vector index in the same database powers the semantic search that finds duplicate Jira
  tickets and recurring cross-prospect feature requests.
- **Cloud Storage.** Holds the raw transcript files; the database keeps a reference and a content hash.

## Observability and security

Every log line for a run is tagged with the run id, so the full reasoning chain of one call can be
retrieved with a single filter in Cloud Logging. Logs contain identifiers and outcomes only, never
transcript content.

Secrets live in Secret Manager and are injected at runtime; connected-tool credentials are encrypted in
the database. The backend runs under a least-privilege service account. See
[SECURITY.md](SECURITY.md) for the full posture.
