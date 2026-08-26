# Software Requirements Specification (SRS)

## Lolae — Autonomous Post-Meeting Agent Fleet for Sales Teams

| | |
|---|---|
| **Version** | 0.1 (hackathon MVP) |
| **Author** | Yaphet |
| **Hackathon** | All Things Agentic (Google) — **Taskmaster track** |
| **Date** | 2026-08-26 |

---

## 1. Introduction

### 1.1 Purpose
This document specifies the requirements for **Lolae**, an autonomous multi-agent system that eliminates the ~45 minutes of post-call administrative work that follows every sales meeting. It is the single source of truth for the hackathon MVP scope: what the system must do, what it explicitly will not do, and how it maps to the hackathon's technical requirements.

### 1.2 Product vision (one paragraph)
The sales rep closes the laptop after a call, and the agent fleet does the rest: it analyzes the transcript, researches the prospect's company with grounded web search, updates the prospect's profile with everything learned, extracts action items, files feature requests as Jira tickets (deduplicating against the existing backlog), and posts a structured briefing to the team's Slack channel. On follow-up calls it remembers everything from prior calls and reasons over the full relationship history. Before the next scheduled call, it proactively posts a prep brief. **The meeting summary is the least interesting output — the actions are the product.**

### 1.3 Positioning vs. existing tools
Otter, Fireflies, Fathom, and Gong stop at *transcription and summarization* — they produce text a human still has to act on. Lolae consumes a finished transcript and produces *completed work*: updated CRM state, groomed backlog, briefed team. It sits downstream of any transcription source, not in competition with them.

### 1.4 Definitions
- **Transcript** — the text record of a finished sales call (speaker-labeled preferred, plain text accepted).
- **Prospect** — a company (and its contacts) being sold to; the unit of persistent memory.
- **Engagement** — the full history of calls, analyses, and actions for one prospect.
- **Action** — a side effect the system performs in an external system (Jira ticket, Slack post, profile write).
- **Run** — one end-to-end pipeline execution triggered by one transcript.

---

## 2. Actors

| Actor | Description |
|---|---|
| **Sales rep** | Uploads / forwards the transcript; reads Slack outputs; the primary beneficiary. |
| **Sales/product team** | Consumes Slack briefings and Jira tickets; sees cross-prospect signals. |
| **Transcription source** | Any external system (or human) that POSTs a finished transcript to the webhook. |
| **Agent fleet** | The autonomous system itself (see §4). |

---

## 3. Scope

### 3.1 In scope (MVP)
1. Transcript ingestion via **Google Meet event subscription** (primary), plus web upload and HTTP webhook (fallback / non-Meet sources).
2. Fully autonomous downstream actions (no human approval gate); global `DRY_RUN` config flag for development.
3. Persistent per-prospect memory across calls (Firestore).
4. Real Jira Cloud and real Slack integrations.
5. Grounded company research via Gemini with Google Search grounding.
6. Pre-call prep briefs and cross-prospect signal aggregation.
7. A minimal web UI: upload transcript, list prospects, view a prospect's engagement history and run log.

### 3.2 Explicitly out of scope (MVP)
1. **Live meeting attendance / recording / real-time transcription** — the system starts where the transcript ends.
2. **General meeting types** — sales calls only.
3. **A full CRM UI** — Firestore is the CRM; Slack is the primary surface.
4. **Human approval workflows** (approve-button flows) — deferred to post-hackathon.
5. Multi-tenancy, billing, user management beyond a single demo workspace.
6. Email sending, calendar write-access.

---

## 4. System overview — the agent fleet

Built on **Google ADK** (Agent Development Kit): one orchestrator agent coordinating six specialist agents. Each specialist has a narrow contract (typed input → typed output → optional side effects), which keeps prompts small, failures isolated, and the architecture diagram honest.

| # | Agent | Responsibility | Side effects |
|---|---|---|---|
| A0 | **Orchestrator** | Sequences the pipeline, passes state, handles per-agent failure (skip-and-log, never abort the run) | none |
| A1 | **Analyst** | Parses transcript → structured `CallAnalysis`: participants, topics, objections, sentiment, feature signals, commitments, action items, next-step hints | none |
| A2 | **Researcher** | Grounded research on the prospect company (Gemini + Google Search grounding): industry, size, funding/news, competitors, tech hints | none |
| A3 | **Memory agent** | Merges `CallAnalysis` + research into the persistent `Prospect` profile; computes deltas vs. previous calls ("pricing objection from call #1 not raised — likely resolved") | Firestore write |
| A4 | **Backlog agent** | For each feature signal: searches Jira for semantically similar existing tickets → **updates/comments** on a match ("also requested by {prospect} on {date}") or **creates** a new ticket with full context | Jira create/update |
| A5 | **Briefing agent** | Composes and posts the structured Slack briefing (see FR-5.2) | Slack post |
| A6 | **Prep agent** *(scheduled, not per-run)* | Runs on a schedule; for prospects with an upcoming/expected follow-up, posts a prep brief: history, open items, unresolved objections, suggested talking points; also posts cross-prospect signals ("3 of last 5 prospects asked for SSO") | Slack post |

**Model:** Gemini 3.5 Flash for all agents (hackathon requirement; also the right cost/latency choice). Structured output (JSON schema / function-calling) for every inter-agent contract.

---

## 5. Functional requirements

### FR-1 Ingestion
- **FR-1.1 Google Meet (primary)** — The system SHALL subscribe to Google Meet conference events via the **Google Workspace Events API**, with events delivered to a Pub/Sub topic. On a *transcript file generated* event (`google.workspace.meet.transcript.v2.fileGenerated`), the system SHALL fetch the meeting details (Meet REST API: participants, start/end time) and the transcript content (transcript entries / Docs export), resolve or prompt for the associated prospect, and start a run — no human action required after the call ends.
- **FR-1.2** The system SHALL renew Workspace Events subscriptions before expiry (subscriptions are time-limited) so ingestion continues unattended.
- **FR-1.3 Upload (fallback)** — The system SHALL accept transcript upload (paste or `.txt`/`.vtt` file) through the web UI, with a required prospect-company name field (autocompleted from existing prospects).
- **FR-1.4 Webhook (fallback)** — The system SHALL expose an authenticated webhook `POST /v1/transcripts` accepting `{prospect, occurred_at, transcript, source}` for any non-Meet transcription source.
- **FR-1.5** All three paths SHALL converge on the same Pub/Sub topic (`transcripts.received`) and return immediately (HTTP 202 with a `run_id` for the synchronous paths); all analysis is asynchronous.
- **FR-1.6** Ingestion SHALL be idempotent: a duplicate transcript (hash or Meet conference-record ID match) for the same prospect is acknowledged but not reprocessed.
- **FR-1.7** When the prospect cannot be resolved automatically from a Meet event (e.g., unknown external attendee domain), the run SHALL be held in a `pending-mapping` state surfaced in the web UI rather than guessed.

### FR-2 Analysis (A1)
- **FR-2.1** The Analyst SHALL produce a `CallAnalysis` with at minimum: participants, call type (discovery/demo/negotiation/follow-up — inferred), topics, explicit customer pain points, feature requests/signals (verbatim quote + interpretation), objections (with type: pricing/security/integration/timing/other), commitments made by either side, action items (owner + due hint), and overall deal-health signal.
- **FR-2.2** Every extracted item SHALL carry a supporting verbatim quote from the transcript (traceability; also powers Jira ticket bodies).

### FR-3 Research (A2)
- **FR-3.1** The Researcher SHALL use Gemini with **Google Search grounding** — no ungrounded "knowledge" about the company may enter the profile.
- **FR-3.2** Research output SHALL include source URLs, stored with the profile.
- **FR-3.3** Research SHALL be skipped (not failed) when the company cannot be confidently identified.

### FR-4 Prospect memory (A3)
- **FR-4.1** The system SHALL maintain one durable `Prospect` document per company containing: firmographics (from research), contacts seen, engagement timeline, cumulative feature interests, objection history with current status (open/resolved), commitments ledger, and deal stage.
- **FR-4.2** On every run after the first, the Memory agent SHALL be given the prior profile and SHALL compute **deltas**: new vs. recurring topics, objections raised/dropped, commitments kept/broken, stage progression. Deltas appear in the Slack briefing.
- **FR-4.3** All prior-call context SHALL be available to A1–A5 during follow-up-call runs (this is the product's core differentiator).
- **FR-4.4** Profile updates SHALL be merges, never overwrites; every run appends an immutable `runs/{run_id}` record (audit trail).

### FR-5 Actions
- **FR-5.1 Jira (A4)**
  - SHALL search existing issues (project-scoped JQL + semantic comparison by Gemini) before any create.
  - On match: SHALL add a comment linking the new request ("Also requested by {prospect} on {date}: '{quote}'") and label the issue with the prospect.
  - On no match: SHALL create an issue with summary, structured description (problem, verbatim quote, prospect context, business impact), labels (`lolae`, prospect slug), and appropriate issue type.
  - SHALL record every Jira action (issue key, action taken) in the run record.
- **FR-5.2 Slack (A5)** — SHALL post one briefing per run to a configured channel containing: prospect header (name, stage, deal health), what's new this call, deltas vs. previous calls (FR-4.2), action items with owners, Jira tickets created/updated (linked), research highlights (linked sources), and recommended next steps. Formatted with Slack Block Kit; skimmable in <30 seconds.
- **FR-5.3 Dry run** — With `DRY_RUN=true`, A4/A5 SHALL log intended actions instead of executing them; the run record marks actions as simulated.

### FR-6 Proactive behavior (A6)
- **FR-6.1** A scheduled job (Cloud Scheduler → Pub/Sub) SHALL run the Prep agent daily.
- **FR-6.2** For any prospect whose analysis indicated an upcoming follow-up (or on-demand via the UI), it SHALL post a **prep brief** to Slack: relationship summary, open items, unresolved objections, suggested talking points.
- **FR-6.3** It SHALL post **cross-prospect signals** when a feature signal recurs across ≥N prospects (default 3), linking the related Jira tickets.

### FR-7 Web UI (minimal)
- **FR-7.1** Upload page (FR-1.1), prospect list, prospect detail (profile + engagement timeline + per-run action log with links to the actual Jira issues and Slack messages), and a run-status view.
- **FR-7.2** The UI is read-mostly; it exists to feed transcripts in and to prove what the agents did. No CRM editing features.

---

## 6. External interfaces

All third-party integrations are consumed through provider-agnostic domain interfaces (see DC-2); the vendors below are the MVP adapter implementations.

| Interface | Direction | Technology | Domain port |
|---|---|---|---|
| Google Meet | in | Workspace Events API → Pub/Sub; Meet REST API + Drive/Docs for transcript fetch; OAuth 2.0 | `MeetingSource` |
| Transcript webhook | in | HTTPS + bearer token, `POST /v1/transcripts` | `MeetingSource` |
| Web UI | in/out | Nuxt.js (TypeScript) + Tailwind CSS, served from Cloud Run | — |
| Gemini 3.5 Flash | out | **Vertex AI** SDK | `LanguageModel` |
| Jira Cloud | out | REST API v3 + JQL search, API token (free Atlassian site) | `TicketTracker` |
| Slack | out | Web API `chat.postMessage`, Block Kit, bot token (free workspace) | `TeamMessenger` |
| Pub/Sub | internal | `transcripts.received`, `meet.events`, `prep.tick` topics | — |

---

## 7. Data model (Firestore)

```
prospects/{prospect_id}
  name, slug, firmographics{...}, research_sources[], stage,
  deal_health, contacts[], feature_interests[], created_at, updated_at
  objections/{objection_id}: type, quote, status(open|resolved), raised_in_run, resolved_in_run?
  commitments/{commitment_id}: by(us|them), text, due_hint, status
  runs/{run_id}: occurred_at, transcript_hash, transcript_uri (Cloud Storage),
                 call_analysis{...}, deltas{...},
                 actions[]: {type(jira_create|jira_update|slack_post), ref, simulated, at}
signals/{signal_id}: canonical_feature, prospect_ids[], jira_key, count
config/app: DRY_RUN, slack_channel, jira_project, thresholds
```

Raw transcripts live in **Cloud Storage**; Firestore stores the URI + hash.

---

## 8. Non-functional requirements

- **NFR-1 Asynchrony** — ingestion responds in <1s; the pipeline runs in the background (Pub/Sub → Cloud Run). A full run completes in <3 minutes.
- **NFR-2 Idempotency & at-least-once safety** — Pub/Sub redelivery MUST NOT duplicate Jira tickets or Slack posts (run-scoped action ledger checked before each side effect).
- **NFR-3 Partial-failure resilience** — one agent failing (e.g., Jira down) skips that agent, logs it, and the run continues; the Slack briefing reports what could not be done.
- **NFR-4 Traceability** — every action links back to a run, and every extracted claim to a transcript quote. Structured logs to Cloud Logging per agent step (reasoning-chain visibility for the demo).
- **NFR-5 Security** — secrets in Secret Manager; webhook bearer auth; Cloud Run service account with least privilege; no transcript content in logs.
- **NFR-6 Cost** — Gemini Flash only; Cloud Run scale-to-zero; fits comfortably in the $150 credit.

### 8.1 Design constraints

- **DC-1 Tech stack** — Backend: **Spring Boot (Java)** built with **Gradle (Kotlin DSL)**, using **ADK for Java** as the agent framework. Frontend: **Nuxt.js (TypeScript)** with **Tailwind CSS**. Single monorepo containing backend, frontend, and infrastructure definitions.
- **DC-2 Integration decoupling** — Business logic SHALL depend only on domain-owned interfaces (ports): `MeetingSource`, `TicketTracker`, `TeamMessenger`, `LanguageModel`. Vendor SDKs and API clients (Meet, Jira, Slack, Vertex AI) live exclusively in adapter implementations behind those ports; no vendor type may appear in domain or agent-logic code. Swapping Jira→Linear or Slack→Teams SHALL require only a new adapter and configuration.
- **DC-3 Configuration-selected adapters** — The active adapter per port is chosen by configuration (Spring profiles/properties), which is also how `DRY_RUN` works: the dry-run mode binds no-op logging adapters to `TicketTracker` and `TeamMessenger` instead of branching inside business logic.

---

## 9. Google Cloud architecture & hackathon compliance

### 9.1 Architecture diagram

```mermaid
flowchart LR
    subgraph Sources
        MEET[Google Meet\nWorkspace Events API\ntranscript generated]
        UI[Web UI - Nuxt\nupload/paste]
        WH[Webhook\nPOST /v1/transcripts]
        SCHED[Cloud Scheduler\ndaily prep tick]
    end

    subgraph GCP["Google Cloud"]
        API[Cloud Run: api\nSpring Boot ingest + Nuxt UI]
        PS[(Pub/Sub\ntranscripts.received / prep.tick)]
        WORKER[Cloud Run: agent-worker\nSpring Boot + ADK Java\nOrchestrator A0]
        subgraph Fleet["ADK agent fleet"]
            A1[A1 Analyst]
            A2[A2 Researcher]
            A3[A3 Memory]
            A4[A4 Backlog]
            A5[A5 Briefing]
            A6[A6 Prep]
        end
        FS[(Firestore\nprospects/runs/signals)]
        GCS[(Cloud Storage\nraw transcripts)]
        VAI[Vertex AI\nGemini 3.5 Flash\n+ Search grounding]
        SM[Secret Manager]
        LOG[Cloud Logging]
    end

    subgraph External
        JIRA[Jira Cloud]
        SLACK[Slack]
    end

    MEET -- Meet events --> PS
    UI --> API
    WH --> API
    API --> GCS
    API --> PS
    SCHED --> PS
    WORKER -- fetch details + transcript --> MEET
    PS --> WORKER
    WORKER --> Fleet
    A1 & A2 & A3 & A4 & A5 & A6 -.-> VAI
    A2 -. Google Search grounding .-> VAI
    A3 --> FS
    A4 --> JIRA
    A5 --> SLACK
    A6 --> SLACK
    A6 --> FS
    WORKER --> LOG
    WORKER --> SM
```

### 9.2 Hackathon requirement mapping

| Requirement | How Lolae satisfies it |
|---|---|
| Gemini 3.5+ via Gemini API or Vertex AI | Gemini 3.5 Flash through **Vertex AI**, all six agents |
| ≥1 Google agent framework | **Google ADK for Java** (orchestrator + specialist agents) |
| ≥1 Google Cloud infra service | **Cloud Run**, **Pub/Sub**, **Firestore**, Cloud Storage, Cloud Scheduler, Secret Manager |
| Beyond standard chat loops / async background | Entire pipeline is a background worker; webhook returns 202; scheduled proactive agent |
| Demo video proof of GCP deployment | Cloud Run dashboard + Cloud Logging agent traces + Vertex AI usage shown on screen |
| Bonus: additional Google model | *(Optional)* Gemma for transcript-chunk pre-classification, or Veo for the demo-video intro |

---

## 10. Demo scenario (the 4-minute video spine)

1. **(0:00)** The problem: 30 seconds — every sales call spawns 45 minutes of admin nobody does well.
2. **(0:30)** Call #1: end a (short, staged) Google Meet call with "Meskel Analytics" and show the transcript event flowing in automatically — or POST the discovery-call transcript to the webhook if Meet can't be staged live. Cut to Slack: briefing appears — profile created, research with sources, 2 Jira tickets created (show them in Jira).
3. **(1:45)** Call #2 (the money shot): upload a follow-up transcript. Slack briefing shows **deltas**: "pricing objection from call #1 was not raised — likely resolved," and the SSO request **comments on the existing ticket** instead of duplicating it.
4. **(2:45)** Proactive: trigger the prep agent — prep brief + cross-prospect signal ("3 prospects now asking for SSO") post to Slack.
5. **(3:15)** Proof: Cloud Run dashboard, Pub/Sub topic, Firestore data, Cloud Logging trace of the agent chain. Close with architecture diagram.

## 11. Build milestones

| # | Milestone | Deliverable |
|---|---|---|
| M1 | Skeleton | Monorepo (Spring Boot + Gradle Kotlin DSL + ADK Java, Nuxt), Cloud Run deploy (api + worker), Pub/Sub wiring, Firestore access — "hello pipeline" end to end |
| M2 | Analyst + Memory | Transcript → CallAnalysis → profile write; second-call deltas working |
| M3 | Actions | Jira create/update with dedup; Slack Block Kit briefing |
| M4 | Research + Prep | Search-grounded research; scheduled prep agent; cross-prospect signals |
| M4b | Meet integration | Workspace Events subscription → Pub/Sub; transcript fetch; prospect resolution + `pending-mapping` flow |
| M5 | UI + polish | Upload/prospect pages; DRY_RUN; idempotency ledger; logging traces |
| M6 | Submission | Demo video, README spin-up guide, architecture diagram, write-up, (bonus) blog + #AllThingsAgenticHackathon post |

## 12. Risks

| Risk | Mitigation |
|---|---|
| Google Meet transcription requires a Workspace edition with transcripts enabled (Business Standard+ / Gemini add-on), OAuth consent setup, and subscription renewal handling | Verify Workspace access on day 0; build FR-1.3/1.4 fallbacks first so the pipeline and demo never depend on Meet; treat Meet as the M4b showcase, not the critical path |
| Jira/Slack setup friction eats build time | Set up free Atlassian site + Slack workspace on day 0, before any code |
| Semantic dedup misfires (dup tickets or wrong merges) | Two-step: JQL candidate search → Gemini pairwise judgment with a conservative threshold; when unsure, create new + cross-link |
| Grounded research hallucination | Grounding mandatory (FR-3.1); profile stores only sourced claims |
| Pub/Sub redelivery double-posting | Action ledger checked before every side effect (NFR-2) |
| Demo transcripts feel fake | Write 3 realistic scripted transcripts early (call 1, call 2, and a second prospect for the signal aggregation) — they are demo assets, treat them as first-class |
