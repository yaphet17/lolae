# Project

Lolae API — autonomous post-meeting agent fleet for sales teams (hackathon MVP). The
requirements live in `../docs/SRS.md`, the north star in `../docs/USER_STORY.md`, and the
phase-by-phase build order in `../docs/IMPLEMENTATION_PLAN.md` (source of truth for scope
and decisions — keep it updated).

# Tech Stack

- Java 21, Gradle with Kotlin DSL, Spring Boot 4.0.x
- Blocking Servlet stack: Spring MVC, Spring Data JPA / Hibernate over HikariCP
- PostgreSQL (+ pgvector via Spring AI vector store) with Flyway migrations; Spring Security; Bean Validation
- Google Cloud: Pub/Sub and GCS through `spring-cloud-gcp` starters; Vertex AI (Gemini) for agents
- Google Identity Platform (Firebase Admin SDK) for auth; MapStruct (`componentModel = "spring"`); springdoc OpenAPI
- Agent fleet built on ADK for Java; the Gen AI SDK (`com.google.genai`, brought by ADK) is the Vertex transport inside the `LanguageModel` adapter (D3 revised — Spring AI is *not* the chat transport; it stays only for the pgvector vector store)

# Build and Test commands

- `./gradlew build` for a full project build
- `./gradlew test` to run the test suite
- `./gradlew bootRun --args='--spring.profiles.active=local'` to start the application locally

# Architecture

- Entry point is `ApiApplication`. Base package is `io.lolae.api`, organized **package by
  feature** (`ingestion`, `run`, `analysis`, `research`, `prospect`, `backlog`,
  `briefing`, `prep`, `messaging`, `ai`, `mapping`, `identity`, `integration/*`, `common`).
  A feature that spans HTTP and persistence is then split **by layer** into sub-packages:
  `web` (controllers + request/response DTOs), `service`, and `domain` (entities,
  repositories, ports, enums, value objects); its `@ConfigurationProperties` record stays at
  the feature root. Single-concern features (`ai`, `analysis`, `research`, `briefing`,
  `backlog`, `messaging`, `common`, `integration/*`) stay flat — don't add empty layer
  sub-packages. Cross-feature access goes through the owning feature's service (or a domain
  event), never another feature's repository.
- The pipeline is asynchronous: ingestion endpoints store the raw transcript in GCS,
  publish to the `transcripts.received` Pub/Sub topic, and return `202` with a `run_id`.
  The subscriber in `run/` executes the orchestrator (A0): a deterministic sequential
  pipeline A1 Analyst → A2 Researcher → A3 Memory → A4 Backlog → A5 Briefing with
  per-step skip-and-log (one failing agent never aborts the run). `prep.tick` drives the
  scheduled A6 Prep agent.
- **Ports and adapters (SRS DC-2/DC-3)** — business logic and agents depend only on
  domain-owned interfaces; vendor SDK types never leave `integration/*`:
  - `LanguageModel` (`ai`) → `VertexGeminiLanguageModel` (ADK + Gen AI SDK, `provider=vertex`-gated); `canned` fixture adapter (fixture queue — tests `enqueue` responses) for tests/local. Agents extend the `ai/Agent` base (typed contract + tracing hooks, NFR-4)
  - `TicketTracker` (`backlog`) → `JiraTicketTracker` (`integration/jira`, REST v3 + JQL + ADF via
    Spring `RestClient` — **no** Atlassian SDK); `log` default. Port carries `search`/`create`/
    `comment`/`addLabels` + neutral `Ticket`/`TicketQuery`/`TicketRequest` records
  - `TeamMessenger` (`messaging`) → `SlackTeamMessenger` (`integration/slack`, `chat.postMessage` +
    Block Kit via `RestClient` — **no** Slack SDK); `log` default. Agents build a vendor-neutral
    `TeamMessage` (a small sealed `Block` set); the Slack adapter renders it to Block Kit, the log
    adapter to text — Block Kit never leaks past the adapter
  - **Multi-tenant Slack/Jira:** these two adapters are **per-owner**, not global singletons. Agents depend on
    resolver ports `TicketTrackers` (`backlog`) / `TeamMessengers` (`messaging`): Jira is user-scoped, so
    Backlog calls `forOwner(accountId, userId)`; Slack is account-scoped (shared by members), so Briefing/Prep
    call `forAccount(accountId)`. `Tenant*` impls (`provider=jira`/`slack`) build+cache the adapter from the
    owner's stored connection; the `Log*` impls (default) return the always-present log adapter. An owner with
    no connection resolves to a **simulated** adapter (`Simulated{TicketTracker,TeamMessenger}` wrapping the log
    adapter, `simulated()` always true) so the ledger stays truthful — degrade, never a real write, never fail.
    The run carries `account_id` + `created_by_user_id`; Backlog/Briefing read them off the run, Prep off the
    prospect. Uploads are stamped from the caller's `CurrentPrincipal`; the machine webhook stays null (no
    account → invisible to every account's UI). There is **no** global `JiraProperties`/`SlackProperties` —
    credentials live only in the connection store.
  - **Generic connection store (`integration/connection`):** one `connections` table holds every external-
    service connection so adding a connector needs no schema change. `ConnectionType` (`JIRA`, `SLACK`, `MEET`,
    …) declares its `OwnerScope` (`ACCOUNT` shared vs `USER` private). `ConnectionService` is the single seam
    that encrypts/decrypts secrets: non-secret settings live in `config` (JSONB), secrets in an encrypted
    `credentials` blob (`SecretCipher`); `external_ref` (+ `external_ref_expire_at`) is the connector routing
    key (e.g. a Meet subscription). Connector facades (`JiraConnectionService`, `SlackConnectionService`,
    `MeetConnections`) map their own fields onto it. Uniqueness: one ACCOUNT connection per `(account, type)`,
    one USER connection per `(account, user, type)`.
  - `MeetingSource` (`ingestion`) → `GoogleMeetMeetingSource` (`provider=meet`, `RestClient`); `noop` default.
    **Multi-tenant SaaS** (per-user OAuth): each member connects their own Google account. Meet is a USER-scoped
    connection in the generic store (refresh token encrypted as its secret, the Workspace-Events subscription
    name as `external_ref`, expiry as `external_ref_expire_at`). The OAuth `state` carries the caller's GIP uid,
    which the callback (no session) resolves back to the internal account/user via `IdentityService`.
    `fetch(subscriptionName, eventRef)` routes the event to the owning connection, mints that user's token
    (`MeetCredentialProvider` + `GoogleOAuthClient`), and returns a `FetchedTranscript` carrying the
    `accountId` + `createdByUserId` + conference id + external attendee domains (from the meeting's **Calendar
    event**, minus the rep's own domain — `AttendeeDomains.external`). `MeetIngestionService` resolves the
    prospect **within the account** (`resolveByDomain(accountId,…)`) and converges onto the run pipeline, or
    holds the run `PENDING_MAPPING` (never guesses, FR-1.7). The connection lifecycle (`MeetConnectionService`:
    OAuth connect/callback/disconnect, create subscription, clock-driven renewal FR-1.2) sits behind the
    `GoogleOAuthClient` + `WorkspaceEventsClient` ports (google adapters gated on `provider=meet`; safe
    unconfigured defaults otherwise).
  - `CrmProvider` (`crm`) → `HubSpotCrmProvider` (`integration/hubspot`, REST v3/v4 via `RestClient`, **no**
    SDK, Private App bearer token); resolver port `CrmProviders.forAccount(accountId)` (CRM is **account-scoped**
    like Slack). Default `LogCrmProviders` returns **empty** (no `log` write adapter — an unconnected account's
    CRM step is simply dormant); `TenantCrmProviders` (`provider=hubspot`) builds+caches the account's adapter.
    **Confirm-before-update:** the pipeline's `CRM_SYNC` step never writes to the CRM — it resolves the CRM
    object (by Meet attendee email on `runs.contact_emails`, else company by domain/name so uploads are covered)
    and persists a `crm/domain/CrmProposal` (add/LLM-merge the "Lolae Summary" via `CrmSummaryAgent`, plus
    empty-field fills). The write happens only when a user approves it through `/v1/crm/proposals/{id}/apply`
    (one proposal per run — unique `run_id` — so redelivery never double-writes). Connecting HubSpot
    provisions the "Lolae Summary" property (contacts + companies) and validates the token. When a CRM is
    connected the orchestrator threads a vendor-neutral `CrmContext` into the Backlog + Briefing agents.
  Adapters are selected saba-style with `@ConditionalOnProperty(prefix = "lolae.<port>",
  name = "provider", havingValue = "...", matchIfMissing = true on the log/noop one)`. Vendor
  adapters fail fast in their constructor when a required secret is blank (so a misconfigured live
  provider never silently no-ops); vendor secrets bind from the environment (relaxed binding), not
  from a forced `${VAR}` in YAML.
  `DRY_RUN` is not a flag checked in business logic — it is realized by the log adapters (which the
  ticket/messenger providers already default to). `lolae.dry-run=true` makes those adapters report
  `simulated()`; the orchestrator records that on the ledger entry (`simulated=true`). Going live is
  setting `providers=jira/slack` (dry-run stays false).
- Which model serves which agent is configuration (`lolae.ai.default-model`,
  `lolae.ai.agents.<agent>.model`), so models can be swapped per task without touching
  agent code. Agent contracts are typed records with JSON-schema structured output; every
  extracted claim carries a verbatim transcript quote (FR-2.2).
- Idempotency: transcript hash / Meet conference-record id dedup at ingestion (FR-1.6),
  and the run's action ledger is consulted before **every** side effect so Pub/Sub
  redelivery never double-posts (NFR-2).
- Prospect binding: a run that already has `prospectId` set before the pipeline runs (a Meet call resolved
  by attendee domain, or a resolved pending-mapping) binds the A3 Memory agent to that prospect via
  `MemoryInput.boundProspectId` — the domain resolution is trusted over the transcript name. Webhook/upload
  runs carry no `prospectId` and resolve the prospect from the analysis name, as before.
- Raw transcripts live in GCS in **all environments** (bucket name is per-environment
  config, no local-filesystem storage mode); Postgres stores the URI + hash.

# Coding conventions

- Keep naming and style consistent with surrounding code. Avoid new dependencies when existing utilities solve the problem.
- This is a blocking stack: controllers and services return plain values (or `ResponseEntity<T>`); never introduce reactive types.
- `RestClient` adapters build their client with the static `RestClient.builder()` in the constructor — there is **no `RestClient.Builder` bean** in the context, so never inject one (the app won't start). To bind `MockRestServiceServer` in a test, add a package-private constructor taking a `RestClient.Builder` alongside the public no-arg one. A vendor adapter is `@ConditionalOnProperty(provider=…)`, off in the `test` profile, so wiring regressions don't surface in normal `@SpringBootTest` runs — guard them with an `ApplicationContextRunner` test that sets the provider property.
- `RestClient` URIs: a value carrying its own `/` (a Google resource name like `subscriptions/{id}`) must be a **literal path segment** (`.uri(b -> b.path("/" + name).build())`), never a `{var}` placeholder — placeholder expansion percent-encodes the slash to `%2F` and the API 404s.
- Layering (within each feature package):
  - Repositories do data access only. Prefer Spring Data derived query methods; use a `Specification` builder for queries whose predicates vary per request.
  - An entity's repository is accessed only from its owning service; other services go through that service so invariants stay in one place.
  - Services hold business logic, are focused and testable, with clear input/output contracts.
  - Controllers handle HTTP mapping and auth: resolve the current user at the controller and pass it down — never re-read the security context deeper in the stack.
- Mapping: entity-to-DTO mapping happens at the controller layer via MapStruct mappers. Services return entities or plain holder records (never DTOs); any association the mapper reads must be fetch-joined inside the service transaction (`open-in-view=false`). Simple records may map via a constructor taking the entity.
- DTO style: request models are mutable beans with fluent setters returning `this`; response models are records. Entities also use fluent setters returning `this`.
- Constructor injection only — no `@Autowired`, no field injection, no Lombok.
- Transactions: `@Transactional` on service methods that write; no annotation on simple finders; `@Transactional(readOnly = true)` when a read spans multiple queries. Exceptions extend `RuntimeException` and roll back writes — use `noRollbackFor` when an expected business outcome's state change must survive.
- Exceptions: new ones extend the shared `LolaeException` hierarchy in `common`, carry an `HttpStatus`, and are mapped in the central `@RestControllerAdvice` handler (RFC 7807 `ProblemDetail`). Use `Throwable` in catch blocks so nothing slips through.
- Inject the shared `Clock` bean instead of calling `Instant.now()` in business logic.
- Comments: sparingly, and only for genuinely non-obvious logic or tradeoffs the code cannot convey. Never restate what the code shows. Follow existing density: no class-level Javadoc on services/configs; entities may carry a single-line purpose Javadoc.
- Configuration properties are records under the owning feature (or `integration/*` for vendor settings) bound with `@ConfigurationProperties`; secrets have no YAML default on purpose — a missing one fails at startup instead of silently pointing at another environment.

# Security

- Never trust the client; only the verified Google Identity Platform ID token identifies the user. The security filter verifies the bearer token with the Firebase Admin SDK (`FirebaseAuth.verifyIdToken`) — see the POC at `~/IdeaProjects/Personal/gip/springboot-gip` for the pattern (a `OncePerRequestFilter` that sets the `SecurityContext`). Auth is enforced at the controller layer; services receive the current user as a parameter.
- **Email verification is a server-side gate, not just UX (Phase 8):** `GipAuthenticationFilter` rejects a verified token whose sign-in provider is `password` but whose email is unverified (`VerifiedEmailPolicy.accepts(emailVerified, signInProvider)`), so bypassing the browser flow does not grant access. Federated providers (Google) are accepted regardless — the provider already vouches for the address.
- **Integration credentials are encrypted at rest:** every connection's secrets (Slack bot token, Jira API token, Meet OAuth refresh token) go through the generic `integration/connection/ConnectionService`, which serializes them and encrypts with `common/security/SecretCipher` (AES-256-GCM, `lolae.security.token-encryption-key`) before they hit the DB. Secrets are decrypted only inside `ConnectionService` and are **never** returned to the client (write-only; `status` endpoints expose `config` only). `SecretCipher` builds on the `common/security/AesGcm` helper.
- **Identity & account scoping:** the internal identity is `identity/User` (`id` + external `auth_provider_id`, the GIP uid); an `Account` is the ownership/sharing boundary, with `account_members` the membership join (teammate invitations are a later phase). A user + personal account are provisioned just-in-time on first authenticated request. Controllers inject `CurrentPrincipal` (resolved by `CurrentPrincipalArgumentResolver` from the security context) and pass `accountId`/`userId` down — never the raw uid. Account-scoped data (`prospects`, `runs`, pending mappings) is filtered by `account_id` in the query (`findByIdAndAccountId` → 404 across accounts) and labelled with `created_by_user_id`; Jira/Meet connections are user-scoped, Slack account-scoped.
- The transcript webhook (`POST /v1/transcripts`) authenticates machine callers with its own bearer token, not a user session.
- Protected-resource lookups include the current scope in the query itself (derived `findByIdAnd...` returning `Optional`, throw not-found when empty) — never fetch by id and compare in Java.
- Entities are always mapped to DTOs without sensitive fields before returning to the client.
- 5xx errors return a generic message; the exception handler logs the real cause. No transcript content in logs (NFR-5).
- Secrets come from Secret Manager in production and `.env`/local config locally; never commit credentials (including the Firebase service-account key).

# Testing

- JUnit 5. Testcontainers PostgreSQL (with pgvector) for integration tests. Use the `test` profile; `spring-security-test` for authenticated web-layer tests.
- Agent tests run against the `canned` `LanguageModel` adapter with fixture responses — no network calls in tests. Side-effect ports run on their `log` adapters. `CannedLanguageModel.embed` returns a deterministic content-hash unit vector, so pgvector dedup is exercised offline; tests sharing the container that assert on dedup must `TicketIndexStore.deleteAll()` in `@BeforeEach` (the `ticket_embeddings` table is shared state).
- Every new agent or pipeline behavior gets a test proving the skip-and-log path and (where it applies) idempotency under redelivery.
- **Tests must load the context without Google ADC** (CI has none): GCP boundaries are mocked in `TestcontainersConfiguration` (`Storage`, `PubSubTemplate`) and the Pub/Sub autoconfigs are excluded in `application-test.yaml`. Firestore autoconfig is disabled globally (`spring.cloud.gcp.firestore.enabled=false`) because `firebase-admin` drags it onto the classpath though we use Postgres. If you add a GCP starter whose autoconfig eagerly resolves credentials, mock or exclude it in the test profile, and sanity-check with `./gradlew build` under a scrubbed-credential env.

# Database and migrations

- The schema is owned by Flyway, not Hibernate (`ddl-auto=validate`); any schema change ships as a plain SQL migration under `src/main/resources/db/migration`.
- Never edit an applied migration; add a new versioned file. Guard DDL with `IF EXISTS`/`IF NOT EXISTS`.
- Ids are `UUID` (`GenerationType.UUID`), timestamps are `Instant`; `created_at`/`updated_at` come from JPA auditing.
- Document-shaped SRS data (call analysis, deltas, firmographics) lives in JSONB columns; fields meaningful to every row become real columns.
- pgvector columns are **not** mapped by Hibernate. The A4 dedup index (`ticket_embeddings`, `vector(768)`) is written and cosine-searched with native SQL in `backlog/TicketIndexStore` (`(embedding <=> CAST(:vec AS vector)) <= :maxDistance` — parenthesize the distance, or operator precedence silently drops the threshold). Embeddings come from `LanguageModel.embed` (D3), never a Spring AI `EmbeddingModel`.

# Environments, infra and deployment

- Exactly two environments: **local** (Docker Compose: Postgres + pgvector, Pub/Sub emulator; real GCS with the local bucket) and **production** (GCP project `lolae-506710`, Cloud Run + Cloud SQL + Pub/Sub + GCS + Cloud Scheduler + Secret Manager).
- All infrastructure is provisioned with **Terraform** under `../infra` — no console-clicked resources.
- GCS bucket names, Pub/Sub topic bindings, and adapter providers are per-environment configuration (`application-local.yaml` vs. production env vars).

# Workflow and change discipline

- Understand scope and acceptance criteria before writing code; resolve ambiguity before implementing behavior that could drift from intent. Scope lives in `../docs/IMPLEMENTATION_PLAN.md` — one phase = one PR.
- `dev` is the integration branch (D7, revised): branch off `dev` with a short descriptive name and open PRs against `dev` with a clear title and a body covering the change and how it was tested. `main` is production and moves only on a deliberate release; both `dev` and `main` must stay deployable.
- Keep commits small and easy to review. Do not reformat unrelated files or rename/move public classes, packages, or resources unless explicitly requested.
- Do not add Claude (or any AI assistant) as a co-author: no `Co-Authored-By: Claude ...` trailer, no "Generated with Claude Code" footer.

# Maintaining this file

When you learn something new about this project — a convention, a gotcha, or a correction to existing guidance — update this file. Keep it concise: record rules, invariants, and non-obvious gotchas, not narrative feature summaries that restate what the code already shows.
