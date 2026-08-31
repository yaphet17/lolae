# Lolae — Implementation Plan

> **This document is the source of truth for how Lolae gets built.** It is a living
> document: update it when scope, ordering, or decisions change (append to the
> [Decision log](#decision-log) and the [Changelog](#changelog), don't silently rewrite
> history). The *what and why* live in [USER_STORY.md](USER_STORY.md) (north star) and
> [SRS.md](SRS.md) (requirements); this file defines *when and in what order*.

| | |
|---|---|
| **Status** | v2 — Phase 9 complete (CRM integration: HubSpot; on branch `phase-9-crm-hubspot`) |
| **Last updated** | 2026-08-31 |
| **Requirement refs** | `FR-x` / `NFR-x` / `DC-x` → [SRS.md](SRS.md); `US-x` → [USER_STORY.md](USER_STORY.md) |

---

## 1. Ground rules

### 1.1 One phase = one PR

Each phase below produces exactly one PR against `dev` (the integration branch; see D7).
A phase's PR must:

1. Deliver every item in its **Deliverables** list and satisfy its **Acceptance criteria**.
2. Include tests for new behavior (unit for domain logic, `@SpringBootTest` + Testcontainers for persistence/messaging, per the saba-api testing style).
3. Update this plan: tick the phase checkbox, note any scope changes in the Changelog.
4. Leave `main` deployable — later phases build on a working system, never on a broken one.

Phases are ordered so that the demo-critical path (US-2 → US-5 → US-4 → US-6) is complete
before the showcase-but-risky Google Meet integration (see SRS §12 risk table), matching
the SRS's "build FR-1.3/1.4 fallbacks first" mitigation.

### 1.2 Reference codebases (style authority)

| Concern | Authority | What we copy |
|---|---|---|
| Backend style | `~/IdeaProjects/Personal/saba/saba-api` | Plain Spring (no Lombok), Java records for DTOs/value objects, constructor injection, SLF4J loggers, `@ConfigurationProperties` records in a dedicated location, MapStruct for entity↔DTO mapping, Flyway migrations, Testcontainers-backed integration tests, springdoc OpenAPI |
| Integration decoupling | saba-api's `EmailProvider` / `BrevoEmailProvider` / `LogEmailProvider` and `FileStorage` / `R2FileStorage` / `LocalFileStorage` | Domain-owned port interface + vendor adapter + **log adapter as the config default** (`@ConditionalOnProperty(..., havingValue = "log", matchIfMissing = true)`). DRY_RUN (FR-5.3, DC-3) is *not a flag checked in business logic* — it is the log adapters being bound instead of the vendor adapters |
| Frontend style | `~/IdeaProjects/Personal/saba/saba-ui` | Nuxt 4 `app/` directory layout, TypeScript, Tailwind, Pinia stores, typed axios `app/services/*-service.ts` layer, `app/composables`, `app/type`, ESLint + `vue-tsc` typecheck scripts |

**One deliberate departure from saba-api:** saba-api is package-by-layer
(`controller/`, `service/`, `entity/`…). Lolae is **package-by-feature** (see §2.2). We
keep saba's class-level conventions inside each feature package.

### 1.3 Google Cloud project, environments, branching

All infra, deploys, and SDK configuration target this project:

| | |
|---|---|
| **Project name** | Lolae |
| **Project ID** | `lolae-506710` |
| **Project number** | `766191478874` |

**Environments (D7):** exactly two — **local** (Docker Compose: Postgres + pgvector,
Pub/Sub emulator; real GCS against the local bucket, D10) and **production** (Cloud Run
et al. in `lolae-506710`). No dev environment for the hackathon.

**Branching (D7, revised):** `dev` is the integration branch — short-named feature
branches are cut **off `dev`** and PR back **into `dev`**. `main` remains the production
branch; `dev` is promoted to `main` for a release. Both `dev` and `main` must stay
deployable at all times.

**Infra (D6):** everything provisioned with **Terraform** under `infra/` — no
console-clicked resources.

**Project guidance:** [api/CLAUDE.md](../api/CLAUDE.md) and
[ui/CLAUDE.md](../ui/CLAUDE.md) carry the coding conventions (adapted from
saba-api/saba-ui); keep them updated as conventions solidify.

### 1.4 Monorepo layout (DC-1)

```
lolae/
  api/      Spring Boot 4 (Gradle Kotlin DSL, Java 21) — ingestion + agent fleet   [exists as skeleton]
  ui/       Nuxt 4 + TypeScript + Tailwind                                          [Phase 5]
  infra/    Deploy scripts / IaC for Cloud Run, Pub/Sub, Cloud SQL, Scheduler       [Phase 1]
  docs/     SRS, user story, this plan, ADR-worthy decisions (below), demo assets
```

---

## 2. Architecture conventions

### 2.1 Ports and adapters (DC-2 / DC-3)

Business logic and agents depend only on these domain-owned interfaces. Vendor SDK types
never leak past the adapter package.

| Port | Owned by (package) | Vendor adapter | Log adapter (default / DRY_RUN) |
|---|---|---|---|
| `LanguageModel` | `ai` | `VertexGeminiLanguageModel` | `CannedLanguageModel` (fixture responses for tests/local) |
| `TicketTracker` | `backlog` | `JiraTicketTracker` | `LogTicketTracker` |
| `TeamMessenger` | `messaging` | `SlackTeamMessenger` | `LogTeamMessenger` |
| `MeetingSource` | `ingestion` | `GoogleMeetMeetingSource` | `NoopMeetingSource` |

Selection is configuration, saba-style:

```yaml
lolae:
  tickets:   { provider: jira }   # jira | log
  messenger: { provider: slack }  # slack | log
  ai:        { provider: vertex } # vertex | canned
```

`DRY_RUN=true` simply sets `tickets.provider=log` and `messenger.provider=slack-dry`
(log adapter that also marks run-ledger actions `simulated=true`, FR-5.3).

### 2.2 Package-by-feature (api)

```
io.lolae.api
  ingestion/    webhook + upload endpoints, transcript store (GCS), dedup hash,
                Pub/Sub publisher, MeetingSource port          (FR-1)
  run/          Run entity + action ledger, orchestrator (A0), Pub/Sub subscriber,
                run-status API                                  (NFR-2, NFR-3)
  analysis/     Analyst agent (A1), CallAnalysis contract       (FR-2)
  research/     Researcher agent (A2), grounded search          (FR-3)
  prospect/     Prospect/objection/commitment entities, Memory agent (A3), deltas (FR-4)
  backlog/      Backlog agent (A4), TicketTracker port, semantic dedup (FR-5.1)
  briefing/     Briefing agent (A5), briefing composition       (FR-5.2)
  prep/         Prep agent (A6), scheduled trigger, cross-prospect signals (FR-6)
  messaging/    TeamMessenger port (shared by briefing + prep)
  ai/           LanguageModel port, per-agent model registry, structured-output helpers
  integration/
    jira/       JiraTicketTracker + Jira REST client + properties
    slack/      SlackTeamMessenger + Block Kit builders + properties
    vertex/     VertexGeminiLanguageModel (Spring AI ChatClient under the hood)
    meet/       GoogleMeetMeetingSource, Workspace Events subscription mgmt
  common/       security, error handling, app properties, clock, config
```

Ports live in the feature that owns the *need*; adapters live under `integration/` and
implement them. Cross-feature communication goes through service interfaces or domain
events, never by reaching into another feature's repository.

### 2.3 Agents and models — pluggable per agent

Every agent (A1–A6) is a thin class with a **typed contract** (record in → record out,
JSON-schema structured output) that calls the `LanguageModel` port. Which underlying
model serves which agent is pure configuration, so models can be swapped or mixed
per task without touching agent code:

```yaml
lolae:
  ai:
    default-model: gemini-3.5-flash
    agents:
      analyst:    { model: gemini-3.5-flash }
      researcher: { model: gemini-3.5-flash, grounding: google-search }
      backlog:    { model: gemini-3.5-flash }   # pairwise dedup judgment
      # any agent can later point at a different model (Pro, Gemma, non-Google) —
      # the port keeps vendor types out of agent code
```

`LanguageModel` exposes capability-oriented methods (`generate(schema, prompt)`,
`generateGrounded(...)` returning text + source URLs, `embed(text)`); the Vertex adapter
maps them onto Spring AI / Vertex SDK calls. Hackathon compliance (Gemini 3.5 via
Vertex, SRS §9.2) is a *configuration default*, not a hard-coding.

**Orchestration (A0)** is deterministic Java in `run/` — a sequential pipeline with
per-step try/catch (skip-and-log, NFR-3) and the action ledger checked before every side
effect (NFR-2). We do not need an LLM to decide the step order; the SRS pipeline is
fixed. The Google-agent-framework requirement (§9.2) is satisfied by building the fleet
on **ADK for Java** where it earns its keep (agent definitions, tool calling, tracing);
if ADK Java friction threatens the schedule, the fallback is documented in D3 below.

### 2.4 Pipeline shape (all phases)

```
[webhook | upload | meet event] → GCS (raw transcript) → Pub/Sub transcripts.received
  → run/ subscriber: create Run (idempotency check FR-1.6)
  → A1 Analyst → A2 Researcher → A3 Memory (deltas) → A4 Backlog → A5 Briefing
  → Run completed; every action recorded in ledger
Cloud Scheduler → Pub/Sub prep.tick → A6 Prep (briefs + cross-prospect signals)
```

Single deployable for now (see D2): the `api` Spring Boot app serves HTTP **and**
consumes Pub/Sub. Splitting a dedicated `agent-worker` Cloud Run service is a
config/deploy change, not a code change, because the subscriber is already decoupled
behind the topic.

---

## Decision log

Decisions that deviate from or refine the SRS. Reversing one requires updating this
table and the affected phase(s), then the SRS.

| # | Decision | Rationale | Status |
|---|---|---|---|
| **D1** | **Cloud SQL Postgres (+ pgvector) instead of Firestore** for prospects/runs/signals (SRS §7 says Firestore) | The generated `api` skeleton already commits to JPA + Flyway + Postgres + Spring AI pgvector; it matches saba-api conventions (entities, migrations, Testcontainers); pgvector gives us embedding-based semantic dedup (FR-5.1) and cross-prospect signal matching (FR-6.3) for free; Cloud SQL still satisfies the "≥1 GCP infra service" requirement alongside Cloud Run/Pub/Sub/GCS. SRS §7's document shapes map to relational tables + JSONB columns. SRS §7 to be amended accordingly. | **Confirmed by user 2026-08-26** |
| **D2** | **Single Cloud Run service** (`api` serves HTTP + consumes Pub/Sub) instead of the SRS's api/worker split, until load or deploy isolation demands otherwise | Halves deploy surface for the hackathon; the async boundary (Pub/Sub) is what matters and it's preserved, so a later split is configuration | Adopted |
| **D3** | **ADK for Java for the agent fleet; the Gen AI SDK (`com.google.genai`, brought by ADK) is the Vertex transport** inside the `LanguageModel` adapter. **Revised 2026-08-26:** Spring AI is *not* the transport — Spring AI 2.0.1 (our pinned BOM) ships no Vertex Gemini module, and ADK carries its own Gemini transport, so pulling Spring AI for chat would add a version-straddling dependency for nothing. Spring AI stays only for the pgvector vector store (Phase 3). ADK and Spring AI are complementary, not substitutes. | ADK satisfies the hackathon framework requirement and gives agent-level tracing; the Gen AI SDK handles Vertex auth/clients/structured output. Agents depend only on the `LanguageModel` port, so the transport choice never leaks past `integration/vertex`. Fallback if ADK Java proves immature mid-build: keep the same agent contracts on the Gen AI SDK directly | Adopted; transport revised 2026-08-26 |
| **D4** | Package-by-feature in `api` (departs from saba-api's package-by-layer) | Requested; agents/features have crisp boundaries that layers would smear | Adopted |
| **D5** | UI phase (5) lands **before** Meet integration (6), inverting SRS M4b/M5 order | Pending-mapping resolution (FR-1.7, US-3) needs UI to exist; Meet is explicitly "showcase, not critical path" (SRS §12) | Adopted |
| **D6** | **Terraform** for all infrastructure provisioning (`infra/`) | User decision; reproducible, reviewable infra; no console-clicked resources | Confirmed by user 2026-08-26 |
| **D7** | **Two environments only (local, production)**; `main` = production. **Branching (revised 2026-08-26):** `dev` is the integration branch — feature branches are cut off `dev` and PR into `dev`; `dev` is promoted to `main` for a release. (Supersedes the original "feature branches off `main`, no `dev` branch".) | User decision; two environments still hold, but the user keeps a `dev` integration branch so `main` only ever moves on a deliberate release | Confirmed by user 2026-08-26; branching revised 2026-08-26 |
| **D8** | **Google Identity Platform** for user auth (backend: Firebase Admin SDK verifying ID tokens in a security filter; frontend: Firebase JS SDK) | User decision; proven pattern in the POC at `~/IdeaProjects/Personal/gip/` (`springboot-gip` filter + `nuxt-gip` sign-in/MFA components); replaces the "minimal auth" placeholder | Confirmed by user 2026-08-26 |
| **D9** | ~~Brevo transactional email behind an `EmailProvider` port~~ — **email stays out of scope per SRS §3.2.6**; no email port or adapter is built. Identity Platform sends its own auth emails. If email ever enters scope, it will follow the saba `EmailProvider`/Brevo pattern | User reverted 2026-08-26: keep email out as the SRS describes | **Reverted 2026-08-26** |
| **D10** | **Real GCS in every environment** (per-environment bucket name), no local-filesystem or emulator storage mode | User decision; one code path for transcript storage, environment differences are pure config | Confirmed by user 2026-08-26 |

---

## Phase overview

| Phase | Name | PR theme | Demo value unlocked | SRS refs |
|---|---|---|---|---|
| [x] 1 | Walking skeleton | Ingestion → Pub/Sub → run record, ports + log adapters, deploy | "hello pipeline" on Cloud Run | M1, FR-1.4–1.6, DC-1–3 |
| [x] 2 | Analyst + Memory | Real Gemini analysis, prospect profiles, deltas | US-2 core, US-5 deltas | M2, FR-2, FR-4 |
| [x] 3 | Actions: Jira + Slack | Dedup-aware tickets, Block Kit briefing, DRY_RUN | US-2 complete, US-5 complete | M3, FR-5 |
| [x] 4 | Research + Prep + Signals | Grounded research, scheduled prep briefs, cross-prospect signals | US-4, US-6 | M4, FR-3, FR-6 |
| [x] 5 | Web UI | Nuxt app: upload, prospects, runs, integrations setup | US-7, US-1 surface | M5, FR-7, FR-1.3 |
| [~] 6 | Google Meet ingestion | Workspace Events → auto pipeline, pending-mapping | US-2 zero-touch, US-3 | M4b, FR-1.1–1.2, FR-1.7 |
| [ ] 7 | Hardening + demo | Idempotency audit, traces, demo assets, README, video | Submission | M5–M6, NFR-1–6 |
| [x] 8 | Multi-tenant SaaS | Auth + per-tenant Slack/Jira, tenant-scoped write path | Real multi-tenant product | FR-5, NFR-5 |
| [x] 9 | CRM integration (HubSpot) | Connector + post-meeting summary/field sync with approval gate | Meetings keep the CRM current | FR-4, FR-7 |

---

## Phase 1 — Walking skeleton (monorepo, ports, pipeline plumbing)

**Goal:** a transcript POSTed to the webhook flows end-to-end — stored in GCS, published
to Pub/Sub, consumed, and persisted as a `Run` with a (stubbed) pipeline execution —
locally via Docker Compose and deployed on Cloud Run.

**Deliverables**
1. Monorepo layout per §1.4; `api` restructured into the package-by-feature tree (§2.2) with empty-but-compiling feature packages.
2. All four ports defined with their **log/no-op adapters** wired by `@ConditionalOnProperty` (vendor adapters come in later phases). Config schema from §2.1 in `application.yaml`.
3. `ingestion/`: authenticated `POST /v1/transcripts` (bearer token, FR-1.4) returning `202 + run_id` (FR-1.5); transcript → GCS, hash-based dedup (FR-1.6); publish to `transcripts.received`.
4. `run/`: `Run` entity + action ledger table (Flyway V1 migrations for prospects/runs/actions/signals per SRS §7 shapes → relational + JSONB, per D1); Pub/Sub subscriber that executes a stub orchestrator (logs each agent step, skip-and-log scaffolding in place); `GET /v1/runs/{id}` status endpoint.
5. Local dev: Docker Compose (Postgres + pgvector, Pub/Sub emulator); **real GCS** with the local-environment bucket (D10 — bucket name per environment, no filesystem fallback); README run instructions.
6. `infra/`: **Terraform** (D6) provisioning Cloud Run, Pub/Sub topics (`transcripts.received`, `prep.tick`), Cloud SQL, per-environment GCS buckets, Secret Manager entries, Identity Platform enablement; deploy of `api` proven.
7. Auth foundation (D8): Google Identity Platform security filter (Firebase Admin SDK `verifyIdToken`, per the `gip` POC pattern) protecting user-facing endpoints; webhook keeps its own machine bearer token.
8. CI: Gradle build + test on PR (GitHub Actions). CD: **Cloud Build** builds/pushes/deploys the `api` image to Cloud Run on push to `main` per D7.

**Acceptance criteria**
- `curl -XPOST /v1/transcripts` (valid token) → 202; the run appears via `GET /v1/runs/{id}` with per-step log entries; re-POSTing the same transcript is acknowledged but creates no second run (FR-1.6).
- Same flow works against the deployed Cloud Run service.
- No vendor SDK import outside `integration/` (checked in review; consider an ArchUnit test).

---

## Phase 2 — Analyst + Prospect memory

**Goal:** real intelligence: transcript → structured `CallAnalysis` → persistent prospect
profile with second-call deltas. The "memory is the product" differentiator (US-5) works
end-to-end, observable via the run record (Slack rendering comes in Phase 3).

**Deliverables**
1. `ai/`: `LanguageModel` port implemented by `integration/vertex` (Spring AI ChatClient → Vertex Gemini), structured-output (JSON schema) support, per-agent model registry (§2.3); `CannedLanguageModel` fixture adapter for tests.
2. ADK-for-Java agent scaffolding (D3): agent base + tracing hooks used by A1 (and all later agents).
3. `analysis/`: Analyst (A1) producing `CallAnalysis` with all FR-2.1 fields; **every extracted item carries a verbatim quote** (FR-2.2) — enforced in the schema.
4. `prospect/`: entities (prospect, contacts, objections, commitments, feature interests) + Memory agent (A3): merge-never-overwrite profile updates (FR-4.4), delta computation vs. prior runs (FR-4.2 — objections raised/dropped, commitments kept/broken, stage progression), full prior context made available to the pipeline (FR-4.3).
5. Orchestrator upgraded from stub: A1 → A3 with real skip-and-log behavior (NFR-3) and per-step structured logging (NFR-4).
6. Demo assets v1: 3 scripted transcripts (prospect A call 1 + call 2, prospect B) checked into `docs/demo/` (SRS §12 — treat as first-class).

**Acceptance criteria**
- Feeding demo call 1 creates a prospect with analysis-derived profile; feeding call 2 produces deltas including "objection X not raised — likely resolved" style entries; both visible in the run record.
- All Vertex/ADK types confined to `ai/` + `integration/vertex`; agent tests run against `CannedLanguageModel` without network.

---

## Phase 3 — Actions: Jira + Slack (+ DRY_RUN)

**Goal:** the product's thesis — *actions over text*. Runs now groom the Jira backlog
without duplicates and post the skimmable Slack briefing. US-2 and US-5 are fully
demonstrable.

**Deliverables**
1. `integration/jira/`: `JiraTicketTracker` (REST v3 + JQL) with properties, token via Secret Manager.
2. `backlog/`: Backlog agent (A4) — two-step dedup per SRS §12: JQL candidate search → embedding similarity (pgvector) shortlist → Gemini pairwise judgment with conservative threshold; on match **comment + label** ("Also requested by {prospect} on {date}: '{quote}'"), on miss **create** with structured description (problem, quote, prospect context, business impact) + labels (FR-5.1); when unsure, create + cross-link.
3. `integration/slack/`: `SlackTeamMessenger` (`chat.postMessage`, Block Kit builders).
4. `briefing/`: Briefing agent (A5) — full FR-5.2 briefing (header/deal health, what's new, deltas, action items, Jira links, next steps), including "what could not be done" when a step was skipped (NFR-3).
5. DRY_RUN wiring end-to-end (DC-3/FR-5.3): log adapters record `simulated=true` actions in the ledger; single env toggle.
6. Idempotency enforcement live: ledger consulted before each side effect; Pub/Sub redelivery test proving no double ticket/post (NFR-2).

**Acceptance criteria**
- Demo call 1 run: ≥1 real Jira ticket created, briefing posted to Slack, both linked from the run ledger. Demo call 2 run: recurring ask **comments on** the existing ticket (zero duplicates), briefing leads with deltas (US-5 "done when").
- Redelivering a processed Pub/Sub message produces zero new side effects.
- With `DRY_RUN=true`, identical run completes with only simulated ledger entries.

---

## Phase 4 — Research, Prep agent, cross-prospect signals

**Goal:** grounded research enriches profiles and briefings; Lolae becomes proactive
(US-4) and pays off for the team (US-6).

**Deliverables**
1. `research/`: Researcher (A2) via `LanguageModel.generateGrounded` — Google Search grounding mandatory (FR-3.1), source URLs stored on the profile (FR-3.2), skip-not-fail when the company can't be identified (FR-3.3). Research highlights added to the briefing.
2. `prep/`: Prep agent (A6) consuming `prep.tick` (Cloud Scheduler → Pub/Sub, FR-6.1); prep briefs for prospects with expected follow-ups + on-demand trigger endpoint (FR-6.2) including the commitments ledger view (US-4).
3. Cross-prospect signals: recurring feature signal across ≥N prospects (config default 3) → signal record + Slack post linking prospects and the Jira ticket (FR-6.3), powered by the same embedding space as Phase 3 dedup.
4. `infra/`: Cloud Scheduler job (Terraform).

**Acceptance criteria**
- Running all three demo transcripts then triggering prep: prep brief posts with history/open items/talking points; a cross-prospect signal posts with correct count and links (US-6 "done when").
- A profile contains zero unsourced research claims.

---

## Phase 5 — Web UI (Nuxt)

**Goal:** the read-mostly web app (FR-7): feed transcripts in, prove what the agents did.

**Deliverables**
1. `ui/` scaffolded per saba-ui conventions (§1.2): Nuxt 4 + TS + Tailwind + Pinia, `app/services` typed API layer against `api`'s OpenAPI, ESLint + typecheck in CI, Dockerfile + Cloud Run deploy.
2. Pages: transcript upload (paste/.txt/.vtt + prospect autocomplete, FR-1.3 → hits the ingestion API); prospect list; prospect detail (profile, engagement timeline, objections/commitments status); run log with per-action links to real Jira issues and Slack messages (US-7); run-status view.
3. Integrations/settings page shell for US-1 (shows connection status for Jira/Slack/Meet; Meet connect flow completed in Phase 6; "test post to Slack" button).
4. Auth via Google Identity Platform (D8): Firebase JS SDK sign-in per the `nuxt-gip` POC, `auth` Pinia store, `authenticated` middleware, ID token attached by the axios plugin — single-workspace scope (SRS §3.2.5).

**Acceptance criteria**
- Upload → pipeline → refreshed prospect detail shows the new run with working Jira/Slack links; a first-time viewer can follow what the agents did without reading logs.

---

## Phase 6 — Google Meet ingestion (zero-touch)

**Goal:** the US-2 zero-touch experience: hang up the call, everything else is automatic;
US-3 pending-mapping is the only human touchpoint.

**Deliverables**
1. `integration/meet/`: OAuth consent flow (from the settings page), Workspace Events API subscription to `google.workspace.meet.transcript.v2.fileGenerated` delivered to Pub/Sub (FR-1.1), **subscription auto-renewal** (FR-1.2).
2. `GoogleMeetMeetingSource`: on event, fetch meeting details (Meet REST) + transcript content (transcript entries / Docs export) and converge onto the same `transcripts.received` flow (FR-1.5); idempotent on conference-record ID (FR-1.6).
3. Prospect resolution from attendee domains; unresolved runs held in `pending-mapping` (FR-1.7) — never guessed (US-3).
4. UI: pending-mapping queue + one-click resolve (new prospect / match existing) that resumes the pipeline; Meet shows "connected" on settings.

**Acceptance criteria**
- A staged Meet call with transcription produces a briefing with no human action; a call with an unknown domain lands in pending-mapping, one click resumes it to completion.
- Subscription renewal path covered by a test (clock-driven) — ingestion continues unattended.

---

## Phase 7 — Hardening, observability, demo package

**Goal:** submission-ready (M6): resilient, traceable, documented, filmed.

**Deliverables**
1. Failure-path audit: forced Jira/Slack/Vertex outages in tests → skip-and-log + briefing reports the gap (NFR-3); end-to-end idempotency re-verification (NFR-2).
2. Observability: structured per-agent-step logs to Cloud Logging with run/agent correlation — the "reasoning-chain visibility" demo view (NFR-4); no transcript content in logs (NFR-5).
3. Security pass: Secret Manager for all secrets, least-privilege service account, webhook auth review (NFR-5).
4. README spin-up guide, architecture diagram export, hackathon write-up; demo script + 4-minute video following SRS §10; (bonus track if time allows, SRS §9.2).

**Acceptance criteria**
- The full SRS §10 demo scenario runs cleanly twice in a row against the deployed system; submission checklist in SRS §9.2 fully satisfied.

---

## Phase 8 — Multi-tenant SaaS: auth + Slack/Jira integration

**Goal:** turn Lolae into a real multi-tenant SaaS — anyone can sign up, and each customer connects their own Slack and Jira so their meetings drive their own tools.

**Deliverables**
1. **Auth (Identity Platform):** email+password **sign-up** with mandatory **email verification** (Google Identity Platform sends the mail); **Google** sign-in/sign-up (provider already enabled); an unverified email+password user is redirected to a **verify-email** page and blocked from the app until verified. The gate is enforced on both ends — the client routes unverified users to verification, and the API rejects an unverified email+password token (`GipAuthenticationFilter` + `VerifiedEmailPolicy`) so bypassing the browser flow does not grant access. Federated (Google) sign-ins are already verified.
2. **Per-tenant Slack + Jira:** each user connects their own Slack (bot token + channel) and Jira (site + email + API token + project) from Settings; credentials are **encrypted at rest** (`SecretCipher`, AES-256-GCM, `lolae.security.token-encryption-key`) in `slack_connections`/`jira_connections` (V8), keyed by GIP uid (the tenant). Connect/status/disconnect endpoints; secrets are write-only (never read back).
3. **Tenant-scoped write path:** `TicketTrackers`/`TeamMessengers` resolver ports resolve the run owner's connected adapter at run time (built + cached per tenant, rebuilt on reconnect). A4 Backlog files into the tenant's Jira, A5 Briefing + A6 Prep post to the tenant's Slack; a tenant with no connection degrades to the log adapter (never fails, NFR-3). Run `tenant_id` is threaded through the pipeline; manual uploads are stamped with the uploader, the machine webhook stays tenant-less.

**Acceptance criteria**
- A new user can sign up (email or Google), verify their email, connect their own Slack + Jira, and have a processed meeting produce a Jira ticket and Slack briefing **in their own workspace**; a second tenant's identical run lands only in the second tenant's tools.

**Scope notes / follow-ups**
- Connections are stored without a live validation call (no network in the save path); bad credentials surface as a skipped-and-logged step on the first run rather than at connect time — a validate-on-connect (like Meet's subscription create → DEGRADED) is a nicety follow-up.
- Cross-prospect signals (A6, `SignalService`) still post via the always-on log messenger — per-tenant signal aggregation (tenant-scoped signal rows + `jira_key` collision scoping) is a separate follow-up, since a signal aggregates across prospects.
- Read APIs (prospect/run lists) remain not tenant-scoped (carried over from the Meet phase) — the broader read-path isolation is still the standing multi-tenant follow-up.

**Self-review fixes (applied)** — from `/code-review high`: an unconnected tenant now resolves to a **simulated** adapter so its ledger records `simulated=true` (no fake "real" `LOG-` actions); transcript-hash dedup is **tenant-scoped** (V9, `COALESCE(tenant_id,'')`) so identical transcripts across tenants get separate runs while the tenant-less webhook still dedups; `SecretCipher` + Meet's `TokenCipher` share a `common/security/AesGcm` helper (crypto de-duplicated, keys stay separate); the per-tenant adapter caches are size-bounded. The one Slack connection = one channel (briefing + prep share it) is intended and left as-is.

---

## Phase 9 — CRM integration (HubSpot)

**Goal:** connect a CRM (starting with HubSpot) so every meeting keeps the customer record current — Lolae maintains a "Lolae Summary" on the contact and fills in fields it learns from the transcript — while a human approves every write. When a CRM is connected, the Backlog and Briefing agents also weave the CRM's contact/company context into their output.

**Deliverables**
1. **HubSpot connector (account-scoped):** `ConnectionType.HUBSPOT` on the generic connection store (no schema change for the connection); a Private App access token connected from Settings, encrypted at rest (`SecretCipher`), write-only. New `crm/` feature package owns the vendor-neutral `CrmProvider`/`CrmProviders` ports + `CrmSummaryAgent`; `integration/hubspot/` owns the REST adapter (`HubSpotCrmProvider`, `RestClient`, no SDK), the connect/status/disconnect controller, and the `TenantCrmProviders` resolver (`@ConditionalOnProperty(lolae.crm.provider=hubspot)`; log/dormant by default). **On connect**, Lolae creates the **"Lolae Summary"** property on contacts and companies via the properties API (which also validates the token) — surfaced to the user by a tooltip on the Settings card.
2. **Post-meeting sync as a proposal (confirm-before-update):** a new `CRM_SYNC` pipeline step resolves the CRM object for the run — **by attendee email** first (Meet attendee emails are now persisted on the run), then **by company** (domain, then name — so **uploads** are covered), narrowing to a company contact when one matches — and builds a proposed change set: add the summary if absent, or an LLM-**merged** update if one exists (`CrmSummaryAgent`), plus **empty-field fills** (`jobtitle`, `company`/`domain`) from the transcript. Nothing is written to the CRM in the pipeline; the proposal is persisted (`crm_proposals`, V15, unique per run for idempotency) for review. The **in-app CRM review queue** (`/crm-review`) shows the resolved object, a per-change diff, and per-change approve/reject; approval writes the selected changes to HubSpot via the adapter.
3. **CRM enrichment for agents (FR-4/FR-7):** when a CRM is connected, the orchestrator resolves the CRM object once and threads a tiny vendor-neutral `CrmContext` (company / contact / job title) into the Backlog (ticket description) and Briefing (Slack section) agents.

**Acceptance criteria**
- Connecting HubSpot creates the "Lolae Summary" property in the portal. A meeting whose contact exists in HubSpot (by attendee email, or — for an upload — by company name/domain) produces a review-queue proposal; **nothing is written until approved**, approval writes exactly the selected changes, and Pub/Sub redelivery never creates a second proposal or double-writes. With a CRM connected, a new ticket/brief carries the CRM contact/company context. `./gradlew build`, `npm run lint/typecheck/build`, and `terraform validate` all green.

**Scope notes / follow-ups**
- Auth is a **Private App access token** (validated on connect), not OAuth — OAuth install can slot behind the same `CrmProvider` port later.
- The lookup email comes from **Meet** attendee emails; the transcript itself carries none. A prospect whose company **isn't in HubSpot at all** is a genuine no-op (Lolae never creates CRM records). Company-name matching is fuzzy by nature — the review card shows the resolved object + how it matched so a bad match is caught before any write.
- Field-fill ships with `jobtitle`←role and `company`/`domain`←prospect, extensible via a small internal map; the summary is deterministic on add and LLM-merged on update.

---

## Deferred follow-ups (revisit after all phases)

Non-blocking improvements parked until the phase work is complete.

| # | Item | Context |
|---|---|---|
| F1 | **Tighten commitment dedup in Memory (A3)** | `ProspectService` dedups commitments by exact normalized text, so re-ingesting the *same* call (or an LLM that rephrases each pass) accumulates near-duplicate commitments on the prospect. Real flows ingest each call once, so this is cosmetic — but a normalized/fuzzy or embedding-based match (like the A4 dedup) would keep the commitments ledger clean. Surfaced during the Phase 3 live smoke test. |

## Changelog

| Date | Change |
|---|---|
| 2026-08-26 | Initial plan (v1): 7 phases, decisions D1–D5 recorded |
| 2026-08-26 | v2 (user feedback): D1 (Postgres) confirmed; added D6 Terraform, D7 two environments + `main`=production branching, D8 Google Identity Platform auth (POC: `~/IdeaProjects/Personal/gip/`), D9 Brevo `EmailProvider` port, D10 real GCS in all environments; `api/CLAUDE.md` and `ui/CLAUDE.md` created from the saba projects' files; Phases 1/4/5 deliverables updated accordingly |
| 2026-08-26 | D9 reverted per user: email stays out of scope (SRS §3.2.6); `EmailProvider` port removed from §2.1 and Phase 1 |
| 2026-08-26 | D7 branching revised per user: `dev` is the integration branch — feature branches cut off `dev`, PR into `dev`; `main` moves only on a deliberate release |
| 2026-08-26 | Phase 1 started on branch `phase-1-walking-skeleton` (off `dev`) |
| 2026-08-26 | Phase 1 **complete**: verified locally (Docker Compose) and on Cloud Run (`https://lolae-api-766191478874.us-central1.run.app`). PR #1 merged to `dev`. |
| 2026-08-26 | Deploy/infra decisions made during Phase 1 bring-up: Terraform **workspaces** isolate state (`default`=local, `production`); **WIF** lets GitHub Actions push images (deployer SA, `artifactregistry.writer` only), `terraform apply` stays local; Dockerfile runs `java -jar` (Boot 4 layered-loader path failed); Cloud SQL pinned `edition=ENTERPRISE`; providers set `user_project_override` for Identity Platform; **Cloud Run `cpu_idle=false`** so the background Pub/Sub subscriber/publisher survive between requests. |
| 2026-08-26 | CD moved from GitHub Actions (`deploy.yml` + WIF/deployer SA) to **Cloud Build**: a `lolae-deploy-main` trigger runs `cloudbuild.yaml` (build → push → `gcloud run services update`) on push to `main`, as a least-privilege `lolae-cloudbuild` SA, over a 2nd-gen GitHub connection (PAT in Secret Manager + GitHub App). `deploy.yml` and the WIF pool/provider + deployer SA removed; GitHub Actions now runs CI only. |
| 2026-08-26 | Known follow-up (hardening): a run whose Pub/Sub publish fails is left orphaned because re-POST dedups on transcript hash without re-publishing — revisit under NFR-2 idempotency (Phase 3/7). |
| 2026-08-26 | Phase 2 started on branch `phase-2-analyst-memory` (off `dev`). |
| 2026-08-26 | **D3 transport revised** (user-confirmed): the `LanguageModel` Vertex adapter uses **ADK for Java + the Gen AI SDK** (`com.google.genai`), not Spring AI — Spring AI 2.0.1 has no Vertex Gemini module and ADK brings its own transport. Spring AI stays only for pgvector. |
| 2026-08-27 | Phase 3 started on branch `phase-3-actions` (off `dev`). |
| 2026-08-27 | Phase 3 **complete**: `TicketTracker`/`TeamMessenger` ports reshaped vendor-neutral (`TicketQuery`/`Ticket`/`addLabels`; `TeamMessage` block model) with a `simulated()` capability for DRY_RUN; `integration/jira` `JiraTicketTracker` (REST v3 + JQL + ADF) and `integration/slack` `SlackTeamMessenger` (`chat.postMessage` + Block Kit), both **`RestClient`, no vendor SDKs** (keeps the DC-2 ArchUnit guard trivially green); A4 `backlog/Backlog` dedup = **persisted pgvector index** (`ticket_embeddings`, V3 migration + native-SQL `TicketIndexStore`) shortlist + JQL candidates → conservative Gemini `DedupVerdict` → comment+label on match / create (cross-link near-miss) on miss; A5 `briefing/Briefing` composes the FR-5.2 briefing **deterministically** (no LLM) as a neutral `TeamMessage`, incl. "what could not be done" (NFR-3); orchestrator consults the ledger before every side effect and posts at most one briefing per run (NFR-2); DRY_RUN is the log adapters reporting `simulated()` (DC-3, single `DRY_RUN` toggle since providers default to `log`). Tests (Testcontainers + canned/log, no ADC): `BacklogDedupTest`, `IdempotencyRedeliveryTest`, `DryRunTest`, `BriefingCompositionTest`. Infra: Secret Manager `lolae-jira-token`/`lolae-slack-token` + Cloud Run env wiring, gated so prod stays deployable until tokens are set. **Scope notes:** A5 is deterministic (more testable, like A3); `CannedLanguageModel.embed` now returns a content-hash unit vector so offline pgvector dedup works and is testable; the canned/log dedup path proves behavior without Jira/Vertex — live create/comment/post smoke test is run separately with the user's Jira/Slack tokens (+ Vertex ADC). |
| 2026-08-27 | Phase 4 started on branch `phase-4-research-prep-signals` (off `dev`). |
| 2026-08-28 | Phase 5 started on branch `phase-5-web-ui` (off `phase-4-research-prep-signals`, stacked). |
| 2026-08-28 | Phase 6 started on branch `phase-6-meet-ingestion` (off `dev`). |
| 2026-08-29 | **Meet direction changed to multi-tenant SaaS (user decision):** each customer connects their own Slack/Jira/Google Meet, so single-workspace (SRS §3.2.5) is superseded for the Meet path. Meet uses **per-user OAuth** (each rep connects their Google account; we store their refresh token + a per-user Workspace Events subscription) rather than one service-account + domain-wide delegation (DWD can't cross into a customer's Workspace). Chosen scopes: `meetings.space.readonly`, `drive.readonly`, `calendar.events.readonly` — the Calendar scope added so **external** attendee domains (prospects) can be read from the meeting's calendar event for zero-touch resolution (Meet participant records don't expose external emails). |
| 2026-08-30 | Phase 6 **Meet go-live fixes** (from live OAuth bring-up): authorize URL now `.encode()`d (unencoded spaces caused `invalid_scope`); scope list defensively space-joined; `MeetEventSubscriber` now `provisioner.ensure(eventsTopic, eventsSubscription)` (local emulator `meet.events`/`.sub` were never created → `NOT_FOUND`), `events-topic` property added. **Per-user target-resource derivation:** the Workspace Events target for a user's Meet transcripts is `//cloudidentity.googleapis.com/users/{id}` (per Google docs — **no `me` alias**), so it's derived at connect time from the connected user's Cloud Identity id, taken from the OpenID **`sub` claim** of the token-exchange `id_token` (`openid` scope already yields it — no extra scope or People-API call); `lolae.meet.target-resource` becomes an optional override. Authoritative values for go-live: Meet Workspace-Events **publisher SA = `meet-api-event-push@system.gserviceaccount.com`** (set `meet_events_publisher_sa`, re-apply for the topic publish grant). Tests updated (`MeetConnectionTest`: derived target + `authorizeUrl` space-encoding) — all green. |
| 2026-08-29 | Phase 6 **SaaS Increment 2 complete** (retrieval + routing + tenancy + UI, offline-tested): the `MeetingSource` port now takes `fetch(subscriptionName, eventRef)` and returns a `tenantId` on `FetchedTranscript`; `GoogleMeetMeetingSource` resolves the event's Workspace Events subscription → owning `MeetConnection` (tenant), mints that user's token (`MeetCredentialProvider`), fetches transcript entries (content) + conference record (id/start) + the meeting's **Calendar event attendees**, and derives **external** prospect domains via `AttendeeDomains.external(emails, repOwnEmail)` (drops the rep's own domain). `MeetEventSubscriber` extracts the subscription from `ce-source` for routing. **Tenant scoping of the Meet write-path** (V7 adds `runs.tenant_id`/`prospects.tenant_id`): `resolveByDomain(tenantId, …)` and `createForMapping(tenantId, …)` are tenant-scoped (a domain known to another tenant does **not** resolve), Meet runs carry `tenant_id`, and the pending-mapping queue + resolve are scoped to the caller's uid. UI: settings **Connect/Disconnect Google Meet** card (`meet-service`, per-user OAuth status) alongside Jira/Slack status. Tests: `AttendeeDomainsTest`, `MeetIngestionTest` (adds cross-tenant non-resolution), `PendingMappingResolveTest` (tenant-threaded) — all green; ui typecheck/lint/build green. **Read APIs (prospect/run lists) are NOT yet tenant-scoped** — that broader multi-tenant isolation (every controller resolving user→tenant, all queries scoped, per-tenant slug uniqueness) is the remaining follow-up. **Blocked (needs user):** live OAuth client + consent verification + a real Meet call to verify the conference-record→calendar-event correlation and transcript fetch against a live tenant. |
| 2026-08-29 | Phase 6 **SaaS Increment 1 complete** (connection lifecycle, offline-tested): per-user `meet_connections` (V6) replacing the single `meet_subscriptions` table; OAuth connect/callback/disconnect + status (`MeetConnectionController`, callback is `permitAll` + signed-state authenticated); refresh tokens **encrypted at rest** (`TokenCipher`, AES-256-GCM, key in Secret Manager); HMAC-signed OAuth `state` (`OAuthStateCodec`); ports `GoogleOAuthClient` + reshaped `WorkspaceEventsClient` (create/renew/delete with the user's token) with `google` adapters (`provider=meet`, fail-fast) and safe unconfigured defaults; `MeetConnectionService` (create subscription on connect, degrade-not-lose on failure, clock-driven per-connection renewal, disconnect deletes the subscription); `MeetCredentialProvider` mints access tokens from stored refresh tokens. Terraform: enable Meet/Workspace Events/Calendar/Drive APIs, `lolae-meet-oauth-client-secret` + `lolae-meet-token-key` secrets, Cloud Run env + `enable_meet` gate, gated Workspace-Events→topic publisher grant. Test `MeetConnectionTest` (callback stores encrypted token + creates subscription; create-failure degrades; clock-driven renewal; disconnect; state tamper-evidence) — all green; tf valid. **Increment 2 (next):** rewire Meet/Drive/Calendar fetch to per-connection tokens, event→connection routing, Calendar-based external-domain resolution, tenant scoping on runs/prospects, UI Connect button. **Blocked (needs user):** OAuth Web client + consent-screen verification (console handshake, not Terraformable), and a live Meet call to verify end-to-end. |
| 2026-08-28 | Phase 6 **offline-buildable slice complete** (live verification still blocked on the user's Workspace/OAuth setup + a real Meet transcript): the whole ingestion→pipeline path behind the Google vendor calls is built and tested. **Prospect resolution by attendee domain** (`prospects.domains` JSONB + `ProspectService.resolveByDomain`); an unresolved domain holds the run in **pending-mapping** (`RunStatus.PENDING_MAPPING`, `runs.pending_context`) rather than guessing (FR-1.7, US-3). **`ingestion/MeetIngestionService`** converges a fetched Meet transcript onto the same run pipeline (FR-1.5), deduped on the **conference-record id** (`runs.meet_conference_id`, unique) and transcript hash (FR-1.6); the **Memory agent binds to the run's resolved `prospectId`** (Meet/resolved-mapping) instead of re-deriving from the transcript name (`MemoryInput.boundProspectId`). **`mapping/`** `GET /v1/pending-mappings` + `POST /v1/pending-mappings/{id}/resolve` (match existing / create new → learns the domain (US-2) → republishes → pipeline resumes). **Subscription auto-renewal** (FR-1.2): `meet_subscriptions` table + clock-driven `MeetSubscriptionService.renewExpiring(now)` behind the `WorkspaceEventsClient` port (`noop` default), swept by a `@Scheduled` gated on `provider=meet`. **`integration/meet/`** adapters (`provider=meet`, fail-fast, ADC token + `RestClient`): `GoogleMeetMeetingSource` (`MeetingSource` reshaped to carry conference id + attendee domains/emails + occurredAt) and `GoogleWorkspaceEventsClient`; `ingestion/MeetEventSubscriber` streams the `meet.events` Pub/Sub subscription (gated). V5 migration. **UI**: real pending-mapping queue + one-click resolve (`MappingResolveCard`), settings shows live integration status via `GET /v1/integrations/status`. Infra: `meet.events` topic + `meet.events.sub`. Tests (offline, canned/log): `MeetIngestionTest` (known-domain auto-run, unknown-domain pending-mapping, conference-id idempotency), `PendingMappingResolveTest` (resolve→resume→completion + domain learned), `MeetSubscriptionRenewalTest` (clock-driven). All green; ui typecheck/lint/build green; terraform valid. **Blocked (needs user):** live OAuth consent client + Workspace Events subscription creation + a real Meet call to prove the end-to-end zero-touch run; the Google adapters/subscriber are structural (ADC-based, unverified against live Meet), gated off by `provider=noop` until then. |
| 2026-08-28 | Phase 5 **complete**: **read/upload API** (user-facing, GIP-guarded) — `ProspectController` (list + `?q=` autocomplete, detail with research/objection/commitment ledgers + run timeline), `RunController` list (`?prospectId=`) and run-action **deep-link `url`s** surfaced from the ledger (US-7), `UploadController` `POST /v1/uploads` (FR-1.3, source UPLOAD); `ReadApiTest`. **`ui/`** Nuxt 4 + TS + Tailwind + Pinia **SPA** (saba-ui conventions): GIP auth via Firebase JS SDK (client plugin awaits first auth state; `auth` store; `authenticated` middleware; axios plugin attaches the live ID token, never cached; 401 → `/login`); typed axios service layer over `api-wrapper`/`ApiResponse`; pages login, prospects list/detail, runs list/detail, upload, pending-mapping shell, settings; Dockerfile + CI lint/typecheck/build job. Verified: api build green, ui typecheck/lint/build green, login renders + auth guard redirects. **Scope notes:** SPA (`ssr:false`) since GIP auth is client-side; A6 on-demand prep wired from the UI (`POST /v1/prep`); the upload's optional prospect hint is informational (the Analyst derives the prospect); live authenticated flows need the workspace Firebase config + running backend; **UI Cloud Run deploy wiring (image build/push trigger) deferred as a follow-up** (Dockerfile ready). |
| 2026-08-28 | Phase 4 **complete**: `research/` Researcher (A2) via `LanguageModel.generateGrounded` — **Google Search grounding** wired in the Vertex adapter (`Tool.googleSearch`), source URLs lifted from `groundingMetadata` and merged onto `prospects.research_sources`, highlights into `firmographics`; grounding is mandatory so an answer with **no sources** (or `UNKNOWN`/blank) is skipped-not-failed and **nothing unsourced enters the profile** (FR-3.1–3.3). Research highlights added to the A5 briefing. `prep/` Prep agent (A6) composes a **deterministic** prep brief (relationship + open-commitments ledger (US-4) + unresolved objections + talking points) posted via `TeamMessenger`; consumes `prep.tick` (`PrepSubscriber`) and an on-demand `POST /v1/prep` (+ `/v1/prep/prospects/{id}`). Cross-prospect signals (FR-6.3): `SignalService.recordDemand` accumulates the distinct prospects behind each A4-groomed ticket (the embedding dedup already converges recurring asks onto one `jira_key`, so the ticket is the signal key), and a prep tick posts each signal that reaches the threshold (default 3) **once** (`posted_at` guard), linking prospects + the Jira ticket. V4 migration adds `signals.jira_url`/`posted_at` + unique `jira_key`. `CannedLanguageModel` gains a grounded-fixture queue. Infra: `prep.tick.sub` pull subscription, **Cloud Scheduler** `lolae-prep-tick` (daily, Terraform) + scheduler service-agent publish grant, Cloud Run `LOLAE_PREP_*` env. Tests (offline, canned/log): `ResearcherTest`, `ResearchPipelineTest` (incl. zero-unsourced-claims), `PrepBriefTest`, `CrossProspectSignalTest` (3 prospects → one signal, idempotent re-tick). **Scope notes:** A2 stores grounded highlights + source URLs (no separate typed firmographics extraction — keeps every stored claim sourced); A6 Prep + signal composition are deterministic like A5; prep eligibility = a prospect with an open commitment or unresolved objection. |
| 2026-08-26 | Phase 2 **complete**: `ai/Agent` base + tracing hooks; `analysis/` Analyst (A1) → typed `CallAnalysis` with per-item quotes (FR-2); `integration/vertex` `VertexGeminiLanguageModel` (ADK/Gen AI, `provider=vertex`-gated); `prospect/` entities + `ProspectService` deterministic merge-never-overwrite + deltas (A3 Memory, FR-4); orchestrator wired A1→A3 with skip-and-log; `CannedLanguageModel` fixture queue; V2 migration adds `prospects.topics`; 3 demo transcripts in `docs/demo/`. Acceptance proven by `AnalystMemoryPipelineTest` (call 1 builds profile, call 2 resolves the security objection + progresses stage) on canned fixtures — no network. **Scope notes:** A3 Memory is deterministic Java (not an LLM) — more testable/reliable; objection recurrence keyed by type (Phase 3 upgrades to embedding similarity); pgvector vector store stays disabled until Phase 3 dedup needs it; grounding source-URL extraction deferred to Phase 4 (Researcher). |
| 2026-08-30 | Phase 7 started on branch `phase-7-hardening-observability` (off `dev`). |
| 2026-08-30 | Phase 7 **offline slice complete** (hardening/observability/security/docs; live acceptance still needs the user): **Observability (NFR-4)** — `common/observability/RunTrace` binds run/tenant to the logging MDC for the whole pipeline execution (`RunService.execute`) and the agent name per step (`Agent.invoke`), so every log line (orchestrator, agents, vendor adapters) carries `run=` and pulls up as one reasoning chain (`jsonPayload.run="…"`); `GoogleCloudLoggingFormatter` (Boot 4 native structured logging, no new deps) emits each event as one JSON line in Cloud Logging's native shape (`severity`+`message`+MDC), **ids only, never transcript content (NFR-5)**, activated **production-only** via the `LOGGING_STRUCTURED_FORMAT_CONSOLE` Cloud Run env (local/tests keep the console pattern). **Failure-path audit (NFR-3/NFR-2)** — `FailurePathAuditTest` drives forced Jira/Slack/Vertex(model) outages through the real `Orchestrator`: only the affected step is recorded SKIPPED, the run still COMPLETES, and the briefing reports the gap; complements `BriefingCompositionTest` + `IdempotencyRedeliveryTest`. **Security pass (NFR-5)** — `docs/SECURITY.md` documents posture (all secrets in Secret Manager via `value_source`; constant-time webhook token; HMAC-signed OAuth state; per-secret + bucket-scoped SA grants). Two fixes: CORS is now configurable (`lolae.cors.allowed-origins`) and **pinned to the UI origin in production** (was `*`+credentials); runtime SA Pub/Sub grant narrowed from `roles/pubsub.editor` to `publisher`+`subscriber` (auto-provision is off in prod, so it never creates topics/subs). Dropped a duplicated `postgres-socket-factory` dependency line. **Docs** — `docs/ARCHITECTURE.md` (as-built mermaid: single Cloud Run + Postgres/pgvector, pipeline sequence, ports/adapters, observability), `docs/DEMO_SCRIPT.md` (4-min SRS §10 spine using the real Acme/Globex demo transcripts + §9.2 submission checklist), README refreshed off the stale "Phase 1" framing. All `./gradlew build` green; `terraform validate` green. **Still blocked on user (acceptance):** the 4-minute demo video + final submission (SRS §9.2/§10 = the deployed system running the demo cleanly twice); optional bonus model. |
| 2026-08-30 | Phase 8 started on branch `phase-8-multitenant-saas` (off `dev`). |
| 2026-08-30 | Phase 8 **complete** (multi-tenant SaaS: auth + Slack/Jira). **Auth** — email+password **sign-up** (`createUserWithEmailAndPassword` + `sendEmailVerification`) and **Google** sign-in/sign-up (`signInWithPopup`); a **verify-email** page (resend + poll + continue) gates unverified email+password accounts, enforced client-side (auth store `needsVerification` + `authenticated` middleware) **and** server-side (`GipAuthenticationFilter` rejects an unverified `password` token via `VerifiedEmailPolicy`; federated providers pass). **Per-tenant integrations** — each user connects their own Slack (bot token + channel) and Jira (site + email + API token + project) from Settings; credentials encrypted at rest (`common/security/SecretCipher` AES-256-GCM, `lolae.security.token-encryption-key`) in `slack_connections`/`jira_connections` (V8), keyed by GIP uid; connect/status/disconnect endpoints, secrets write-only. **Tenant-scoped write path** — new `TicketTrackers`/`TeamMessengers` resolver ports (Log* default, Tenant* on `provider=jira/slack`) resolve+cache the run owner's adapter (rebuilt on reconnect, log fallback when unconnected); A4 Backlog files into the tenant's Jira, A5 Briefing + A6 Prep post to the tenant's Slack; `run.tenant_id` threaded through (uploads stamped with the uploader, webhook stays null); global `JiraProperties`/`SlackProperties` + the global-provider `IntegrationController` removed. Infra: `lolae-token-encryption-key` secret + accessor; providers switch to the tenant resolvers when the key is set. Tests: `VerifiedEmailPolicyTest`, `SecretCipherTest`, `TenantTicketTrackersTest`; `FailurePathAuditTest` reworked onto the resolvers; `./gradlew build`, ui lint/typecheck/build, and `terraform validate` all green. **Scope notes:** connections stored without a live validation call (bad creds surface as a skipped step on first run); cross-prospect signals still post via the log messenger (per-tenant signal aggregation is a follow-up); read APIs still not tenant-scoped. **Manual (user):** create the Identity Platform email/password provider + verification template, generate the `lolae-token-encryption-key`, and connect a real Slack/Jira to prove end-to-end. |
| 2026-08-30 | Phase 8 **self-review fixes** (`/code-review high`, on PR #25): (1) an **unconnected tenant** now resolves to a **simulated** adapter (`Simulated{TicketTracker,TeamMessenger}` wrapping the log adapter, `simulated()`=true) so its ledger records `simulated=true` instead of fake non-simulated `LOG-` "created" actions; (2) transcript-hash dedup is **tenant-scoped** (V9 drops the global `transcript_hash` UNIQUE, adds a unique on `COALESCE(tenant_id,'')`+`transcript_hash`; `RunService.findByTranscriptHashForTenant`) so identical transcripts across tenants get separate runs while the tenant-less webhook still dedups (NFR-2); (3) `SecretCipher` + Meet `TokenCipher` now share `common/security/AesGcm` (crypto de-duplicated, keys stay separate); (4) per-tenant adapter caches are size-bounded. Tests: `TenantTranscriptDedupTest`, updated `TenantTicketTrackersTest` (asserts simulated fallback with dry-run off). `./gradlew build` green. The one-Slack-connection = one-channel behavior (briefing+prep share it) is intended, left as-is. |
| 2026-08-31 | Phase 9 started on branch `phase-9-crm-hubspot` (off `dev`). |
| 2026-08-31 | Phase 9 **complete** (CRM integration: HubSpot). **Connector** — `ConnectionType.HUBSPOT` (ACCOUNT-scoped) on the generic connection store; new vendor-neutral `crm/` feature package (`CrmProvider`/`CrmProviders` ports, `CrmSummaryAgent`, `CrmSyncService`, `crm_proposals` domain + review controller) and `integration/hubspot/` adapter (`HubSpotCrmProvider` via `RestClient`, no SDK; connect/status/disconnect controller; `TenantCrmProviders` gated on `lolae.crm.provider=hubspot`, log/dormant by default). Connect uses a **Private App access token** (encrypted via `SecretCipher`, write-only) and **ensures the "Lolae Summary" property** on contacts + companies (also validates the token) — surfaced by a tooltip on the Settings card. **Post-meeting sync (confirm-before-update)** — a new `CRM_SYNC` orchestrator step resolves the CRM object (by Meet **attendee email**, now persisted on `runs.contact_emails`, then by **company** domain/name so **uploads** are covered) and persists a proposed change set (`crm_proposals`, V15, unique per run for NFR-2): summary **add** (deterministic) or LLM-**merged update** (`CrmSummaryAgent`), plus empty-field fills (`jobtitle`, `company`/`domain`). Nothing is written in the pipeline; the **in-app review queue** (`/crm-review`) approves per-change, and approval writes the selected fields via the adapter. **Agent enrichment** — a tiny `CrmContext` (company/contact/job title) is threaded into A4 Backlog (ticket) + A5 Briefing (Slack) when a CRM is connected. Infra: `LOLAE_CRM_PROVIDER` wired to `hubspot` when the integrations key is present (reuses `lolae.security.token-encryption-key`, no new secret). Tests: `HubSpotCrmProviderTest` (MockRestServiceServer), `CrmSyncServiceTest` (add/update/company-resolution/idempotency/apply/reject), `CrmProvidersWiringTest`. `./gradlew build`, ui lint/typecheck/build, and `terraform validate` all green. **Scope notes:** Private App token (not OAuth); lookup email is Meet-sourced; a company absent from HubSpot is a genuine no-op; company-name matching is fuzzy but surfaced on the review card. **Manual (user):** create a HubSpot Private App with CRM read/write scopes, set the encryption key + `LOLAE_CRM_PROVIDER=hubspot` in prod, and connect it to prove end-to-end. |
| 2026-08-31 | Phase 9.1 **CRM lifecycle + tasks** (branch `feat/crm-lifecycle-tasks`, off `dev`). The `CRM_SYNC` proposal now carries two more agent-decided change kinds, both still behind the confirm-before-write gate (nothing autonomous). New `CrmActionAgent` (`crm-action`) reads the call + deltas + the record's current lifecycle stage and returns an optional target stage and tasks. **`LIFECYCLE_UPDATE`** — advances HubSpot `lifecyclestage` to one of the **portal's own** configured options (read via `CrmProvider.lifecycleStages(objectType)` → `/crm/v3/properties/{obj}/lifecyclestage`), **advance-only** (never demotes: guarded by `displayOrder`; a record whose current stage can't be located is never moved); applied as a plain property patch. **`TASK_CREATE`** — HubSpot task engagements (`CrmProvider.createTask`, POST `/crm/v3/objects/tasks` + HUBSPOT_DEFINED association 204/192) from **rep-owned action items** only (owner us-side/first-person/unattributed; clear prospect-owned excluded), assigned to the contact's `hubspot_owner_id`, due date parsed from the item's `dueHint` (defaulting to +3 business days). `CrmChange` gained an optional `CrmTaskDraft` payload (JSONB-additive, no migration); `apply` splits selected changes into property writes vs task creates; the lifecycle/task augmentation is its own guarded step so a model outage or a HubSpot read error still leaves the summary/field proposal intact (skip-and-log). Review DTO (`CrmChangeView.TaskView`) exposes task title/body/due/priority. Tests: `CrmActionAgentTest`, extended `CrmSyncServiceTest` (advance, no-regression, task owner/due, apply writes+tasks) and `HubSpotCrmProviderTest` (stage parse in funnel order, task POST shape). Full `./gradlew test` green. |
