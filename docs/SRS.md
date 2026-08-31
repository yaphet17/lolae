# Software Requirements Specification (SRS)

## Lolae - Autonomous Post-Meeting Agent Fleet for Sales Teams

| | |
|---|---|
| **Version** | 1.0 |
| **Author** | Yaphet |
| **Product** | Multi-tenant SaaS - autonomous post-meeting agent fleet |

> This is the requirements reference. The *what the user experiences* lives in
> [USER_STORY.md](USER_STORY.md); the *as-built* system and its decisions live in
> [ARCHITECTURE.md](ARCHITECTURE.md) and [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md). Where an
> implementation decision (D1–D10) refined a requirement below, the as-built behavior wins and this
> document notes it.

---

## 1. Introduction

### 1.1 Purpose
This document specifies the requirements for **Lolae**, an autonomous multi-agent system that
eliminates the ~45 minutes of post-call administrative work that follows every sales meeting: what the
system must do and what it explicitly will not do.

### 1.2 Product vision (one paragraph)
The sales rep closes the laptop after a call, and the agent fleet does the rest: it analyzes the
transcript, researches the prospect's company with grounded web search, updates the prospect's profile
with everything learned, extracts action items, files feature requests as Jira tickets (deduplicating
against the existing backlog), keeps the CRM current (with human approval), and posts a structured
briefing to the team's Slack channel. On follow-up calls it remembers everything from prior calls and
reasons over the full relationship history. Before the next scheduled call, it proactively posts a prep
brief. **The meeting summary is the least interesting output - the actions are the product.**

### 1.3 Positioning vs. existing tools
Otter, Fireflies, Fathom, and Gong stop at *transcription and summarization* - they produce text a
human still has to act on. Lolae consumes a finished transcript and produces *completed work*: updated
CRM state, groomed backlog, briefed team. It sits downstream of any transcription source, not in
competition with them.

### 1.4 Definitions
- **Transcript** - the text record of a finished sales call (speaker-labeled preferred, plain text accepted).
- **Prospect** - a company (and its contacts) being sold to; the unit of persistent memory.
- **Engagement** - the full history of calls, analyses, and actions for one prospect.
- **Action** - a side effect the system performs in an external system (Jira ticket, Slack post, CRM write, profile write).
- **Run** - one end-to-end pipeline execution triggered by one transcript.
- **Account / tenant** - the ownership and sharing boundary; a customer workspace. **User** - a person who authenticates and belongs to one or more accounts.

---

## 2. Actors

| Actor | Description |
|---|---|
| **Sales rep** | Uploads / forwards the transcript; reads Slack outputs; approves CRM writes; the primary beneficiary. |
| **Sales/product team** | Consumes Slack briefings and Jira tickets; sees cross-prospect signals. |
| **Transcription source** | Any external system (or human) that POSTs a finished transcript to the webhook. |
| **Agent fleet** | The autonomous system itself (see §4). |

---

## 3. Scope

### 3.1 In scope
1. Transcript ingestion via **Google Meet event subscription** (primary), plus web upload and HTTP webhook.
2. Autonomous downstream actions (no approval gate for Jira/Slack/profile); a global `DRY_RUN` config flag.
3. Persistent per-prospect memory across calls (Cloud SQL Postgres, D1).
4. Real Jira Cloud and real Slack integrations, **connected per tenant**.
5. Grounded company research via Gemini with Google Search grounding.
6. Pre-call prep briefs and cross-prospect signal aggregation.
7. CRM integration (**HubSpot**) that keeps the customer record current under a **human approval gate**.
8. **Multi-tenancy**: user sign-up/auth (Identity Platform), accounts, and per-tenant connected tools.
9. A web UI: upload transcript, list prospects, view engagement history and run log, resolve
   pending mappings, review CRM proposals, and manage connections.

### 3.2 Explicitly out of scope
1. **Live meeting attendance / recording / real-time transcription** - the system starts where the transcript ends.
2. **General meeting types** - sales calls only.
3. **A full CRM UI** - Lolae maintains specific fields on the connected CRM; Slack is the primary surface.
4. Approval workflows for Jira/Slack actions (those remain autonomous); the approval gate applies to **CRM writes** only.
5. Billing and self-serve plan management.
6. Email sending, calendar write-access.

---

## 4. System overview - the agent fleet

One orchestrator agent coordinates the specialist agents. Each specialist has a narrow contract (typed
input → typed output → optional side effects), which keeps prompts small, failures isolated, and the
architecture honest.

| # | Agent | Responsibility | Side effects |
|---|---|---|---|
| A0 | **Orchestrator** | Sequences the pipeline, passes state, handles per-agent failure (skip-and-log, never abort the run) | none |
| A1 | **Analyst** | Parses transcript → structured `CallAnalysis`: participants, topics, objections, sentiment, feature signals, commitments, action items, next-step hints | none |
| A2 | **Researcher** | Grounded research on the prospect company (Gemini + Google Search grounding): industry, size, funding/news, competitors, tech hints | none |
| A3 | **Memory agent** | Merges `CallAnalysis` + research into the persistent `Prospect` profile; computes deltas vs. previous calls (deterministic) | profile write |
| A4 | **Backlog agent** | For each feature signal: searches Jira for semantically similar existing tickets → **updates/comments** on a match or **creates** a new ticket with full context | Jira create/update |
| A5 | **Briefing agent** | Composes and posts the structured Slack briefing (deterministic, FR-5.2) | Slack post |
| - | **CRM sync** (`CrmSummaryAgent`, `CrmActionAgent`) | Resolves the CRM object and **proposes** a "Lolae Summary" update, field fills, an advance-only lifecycle stage, and rep tasks - persisted for approval, never auto-written | CRM write (on approval only) |
| A6 | **Prep agent** *(scheduled)* | For prospects with an upcoming follow-up, posts a prep brief; also posts cross-prospect signals (deterministic) | Slack post |

**Model:** Gemini 3.5 Flash (default) for the model-calling agents (A1/A2/A4 + CRM agents), via
**Vertex AI**. Structured output (JSON schema) for every inter-agent contract. Which model serves which
agent is configuration, so models can be swapped per task without touching agent code.

---

## 5. Functional requirements

### FR-1 Ingestion
- **FR-1.1 Google Meet (primary)** - The system SHALL subscribe to Google Meet conference events via the **Google Workspace Events API** (per-user OAuth), with events delivered to a Pub/Sub topic. On a *transcript file generated* event, the system SHALL fetch the meeting details and transcript content, resolve or prompt for the associated prospect, and start a run - no human action required after the call ends.
- **FR-1.2** The system SHALL renew Workspace Events subscriptions before expiry so ingestion continues unattended.
- **FR-1.3 Upload (fallback)** - The system SHALL accept transcript upload (paste or `.txt`/`.vtt` file) through the web UI, with an optional prospect-company name hint.
- **FR-1.4 Webhook (fallback)** - The system SHALL expose an authenticated webhook `POST /v1/transcripts` for any non-Meet transcription source.
- **FR-1.5** All three paths SHALL converge on the same Pub/Sub topic (`transcripts.received`) and return immediately (HTTP 202 with a `run_id` for the synchronous paths); all analysis is asynchronous.
- **FR-1.6** Ingestion SHALL be idempotent: a duplicate transcript (hash - tenant-scoped - or Meet conference-record ID match) is acknowledged but not reprocessed.
- **FR-1.7** When the prospect cannot be resolved automatically (e.g., unknown external attendee domain), the run SHALL be held in a `pending-mapping` state surfaced in the web UI rather than guessed.

### FR-2 Analysis (A1)
- **FR-2.1** The Analyst SHALL produce a `CallAnalysis` with at minimum: participants, call type, topics, customer pain points, feature requests/signals, objections (typed), commitments, action items (owner + due hint), and an overall deal-health signal.
- **FR-2.2** Every extracted item SHALL carry a supporting verbatim quote from the transcript (traceability; also powers Jira ticket bodies).

### FR-3 Research (A2)
- **FR-3.1** The Researcher SHALL use Gemini with **Google Search grounding** - no ungrounded "knowledge" about the company may enter the profile.
- **FR-3.2** Research output SHALL include source URLs, stored with the profile.
- **FR-3.3** Research SHALL be skipped (not failed) when the company cannot be confidently identified.

### FR-4 Prospect memory (A3)
- **FR-4.1** The system SHALL maintain one durable `Prospect` record per company (per account) containing: firmographics, contacts, engagement timeline, cumulative feature interests, objection history with status, commitments ledger, and deal stage.
- **FR-4.2** On every run after the first, the Memory agent SHALL compute **deltas**: new vs. recurring topics, objections raised/dropped, commitments kept/broken, stage progression. Deltas appear in the Slack briefing.
- **FR-4.3** All prior-call context SHALL be available to the pipeline during follow-up-call runs (the product's core differentiator).
- **FR-4.4** Profile updates SHALL be merges, never overwrites; every run appends an immutable run record (audit trail).

### FR-5 Actions
- **FR-5.1 Jira (A4)** - SHALL search existing issues (project-scoped JQL + pgvector semantic comparison) before any create. On match: comment linking the new request and label the issue with the prospect. On no match: create an issue with summary, structured description (problem, verbatim quote, prospect context, business impact), and labels. Every Jira action is recorded in the run ledger. Jira is connected **per user**.
- **FR-5.2 Slack (A5)** - SHALL post one briefing per run to the account's configured channel: prospect header, what's new, deltas (FR-4.2), action items, Jira tickets created/updated (linked), research highlights (linked), and recommended next steps. Block Kit; skimmable in <30 seconds. Slack is connected **per account**.
- **FR-5.3 Dry run** - With `DRY_RUN=true`, A4/A5 SHALL log intended actions instead of executing them; the run record marks actions as simulated. (Realized by binding the log adapters, DC-3 - not a branch in business logic.)

### FR-6 Proactive behavior (A6)
- **FR-6.1** A scheduled job (Cloud Scheduler → Pub/Sub) SHALL run the Prep agent.
- **FR-6.2** For any prospect with an open commitment or unresolved objection (or on-demand via the UI), it SHALL post a **prep brief** to Slack: relationship summary, open items, unresolved objections, suggested talking points.
- **FR-6.3** It SHALL post **cross-prospect signals** when a feature signal recurs across ≥N prospects (default 3), linking the related Jira ticket.

### FR-7 Web UI
- **FR-7.1** Sign-in (Identity Platform), upload page, prospect list, prospect detail (profile + engagement timeline + per-run action log linking to the actual Jira issues and Slack messages), run-status view, pending-mapping queue, CRM review queue, and a Settings page to connect Meet/Jira/Slack/HubSpot.
- **FR-7.2** The UI is read-mostly for prospect data; it exists to feed transcripts in, prove what the agents did, and approve CRM writes.

### FR-8 CRM integration (HubSpot)
- **FR-8.1** A tenant SHALL connect HubSpot (Private App token, encrypted at rest, account-scoped); on connect the system provisions a "Lolae Summary" property on contacts and companies and validates the token.
- **FR-8.2** A `CRM_SYNC` pipeline step SHALL resolve the CRM object (by Meet attendee email, else company by domain/name) and **persist a proposed change set** - never writing to the CRM inside the pipeline. Exactly one proposal per run (idempotent under redelivery).
- **FR-8.3** Proposed changes SHALL cover: add/LLM-merge the "Lolae Summary", empty-field fills (e.g. job title, company/domain), an **advance-only** lifecycle-stage change (never a demotion), and rep-owned task creation.
- **FR-8.4** A user SHALL approve or reject each change in an in-app review queue; only approved changes are written to the CRM.
- **FR-8.5** When a CRM is connected, the orchestrator SHALL thread a vendor-neutral `CrmContext` (company/contact/job title) into the Backlog and Briefing agents.

---

## 6. External interfaces

All third-party integrations are consumed through provider-agnostic domain interfaces (see DC-2); the
vendors below are the current adapter implementations.

| Interface | Direction | Technology | Domain port |
|---|---|---|---|
| Google Meet | in | Workspace Events API → Pub/Sub; Meet REST + Calendar/Drive; per-user OAuth 2.0 | `MeetingSource` |
| Transcript webhook | in | HTTPS + bearer token, `POST /v1/transcripts` | `MeetingSource` |
| Web UI | in/out | Nuxt 4 (TypeScript) + Tailwind, Cloud Run (`lolae-ui`) | - |
| Gemini 3.5 Flash | out | **Vertex AI** (ADK + Gen AI SDK) | `LanguageModel` |
| Jira Cloud | out | REST API v3 + JQL, API token (per user) | `TicketTracker` |
| Slack | out | Web API `chat.postMessage`, Block Kit, bot token (per account) | `TeamMessenger` |
| HubSpot | out | REST v3/v4, Private App token (per account) | `CrmProvider` |
| Identity Platform | in | Firebase Admin SDK (verify ID token) / Firebase JS SDK | - |
| Pub/Sub | internal | `transcripts.received`, `meet.events`, `prep.tick` topics | - |

---

## 7. Data model (Cloud SQL Postgres + pgvector, D1)

Relational tables with JSONB columns for document-shaped data; pgvector for semantic dedup.

```
accounts / users / account_members         tenancy: ownership + membership
connections                                every external connection (Jira/Slack/Meet/HubSpot);
                                           encrypted credentials, JSONB config, external_ref, scope
prospects                                  name, slug, firmographics (JSONB), research_sources,
                                           stage, deal_health, contacts, feature_interests, domains,
                                           account_id  + objections / commitments ledgers
runs                                       occurred_at, transcript_hash, transcript_uri (GCS),
                                           meet_conference_id, account_id, created_by_user_id,
                                           contact_emails, call_analysis / deltas (JSONB), status
actions                                    per-run ledger: agent, type, ref, simulated, at
signals                                    canonical_feature, prospect_ids, jira_key, count
ticket_embeddings                          pgvector(768) index for A4 dedup (native SQL)
crm_proposals                              one per run; the confirm-before-write CRM change set
```

Raw transcripts live in **Cloud Storage** (D10); Postgres stores the URI + hash.

---

## 8. Non-functional requirements

- **NFR-1 Asynchrony** - ingestion responds in <1s; the pipeline runs in the background (Pub/Sub → Cloud Run).
- **NFR-2 Idempotency & at-least-once safety** - Pub/Sub redelivery MUST NOT duplicate Jira tickets, Slack posts, or CRM proposals (run-scoped action ledger + unique constraints checked before each side effect).
- **NFR-3 Partial-failure resilience** - one agent failing skips that agent, logs it, and the run continues; the Slack briefing reports what could not be done.
- **NFR-4 Traceability** - every action links back to a run, and every extracted claim to a transcript quote. Structured logs to Cloud Logging per agent step (reasoning-chain visibility).
- **NFR-5 Security** - secrets in Secret Manager; connection credentials encrypted at rest; webhook bearer auth; least-privilege Cloud Run service account; no transcript content in logs. See [SECURITY.md](SECURITY.md).
- **NFR-6 Cost** - Gemini Flash; Cloud Run scale-to-zero for the UI (the api keeps CPU allocated so the background subscriber survives between requests).

### 8.1 Design constraints

- **DC-1 Tech stack** - Backend: **Spring Boot 4 (Java 21)**, **Gradle (Kotlin DSL)**, **ADK for Java** as the agent framework. Frontend: **Nuxt 4 (TypeScript)** + **Tailwind**. Single monorepo (backend, frontend, infra).
- **DC-2 Integration decoupling** - Business logic SHALL depend only on domain-owned ports: `MeetingSource`, `TicketTracker`, `TeamMessenger`, `CrmProvider`, `LanguageModel`. Vendor SDKs/clients live exclusively in adapters behind those ports; no vendor type appears in domain or agent-logic code. Swapping a vendor SHALL require only a new adapter and configuration.
- **DC-3 Configuration-selected adapters** - The active adapter per port is chosen by configuration (Spring properties), which is also how `DRY_RUN` works: it binds the log adapters instead of branching inside business logic.

---

## 9. Google Cloud architecture

The as-built architecture (diagrams: system, pipeline sequence, ports/adapters, data model) is in
[ARCHITECTURE.md](ARCHITECTURE.md).

| Layer | Google Cloud services |
|---|---|
| Compute | **Cloud Run** - `lolae-api` (Spring Boot: ingest + orchestrator + read API) and `lolae-ui` (Nuxt SPA) |
| Messaging | **Pub/Sub** - `transcripts.received`, `meet.events`, `prep.tick` |
| Data | **Cloud SQL** (Postgres + pgvector), **Cloud Storage** (raw transcripts) |
| AI | **Vertex AI** - Gemini 3.5 Flash + Google Search grounding |
| Scheduling | **Cloud Scheduler** - daily prep tick |
| Identity & secrets | **Identity Platform** (user auth), **Secret Manager** |
| Observability | **Cloud Logging** - structured per-run reasoning traces |
| Framework | **Google ADK for Java** (agent fleet) + Gen AI SDK (Vertex transport) |

---

## 10. Demo scenario

The end-to-end walkthrough (ingestion → memory/deltas → dedup → CRM review → prep + cross-prospect
signal → Cloud proof) is scripted in [DEMO_SCRIPT.md](DEMO_SCRIPT.md), driven by the sample transcripts
in [demo/](demo/).

## 11. Risks

| Risk | Mitigation |
|---|---|
| Google Meet transcription requires a Workspace edition with transcripts enabled, OAuth consent, and subscription renewal | Web upload / webhook are always-available fallbacks so the pipeline never depends on Meet; subscriptions auto-renew (FR-1.2) |
| Semantic dedup misfires (dup tickets or wrong merges) | Two-step: JQL candidate search → pgvector shortlist → Gemini pairwise judgment with a conservative threshold; when unsure, create new + cross-link |
| Grounded research hallucination | Grounding mandatory (FR-3.1); profile stores only sourced claims |
| Pub/Sub redelivery double-posting | Action ledger + unique constraints checked before every side effect (NFR-2) |
| CRM mis-resolution (fuzzy company-name match) | The review card shows the resolved object and how it matched; nothing is written without approval (FR-8.4) |
