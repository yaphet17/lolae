# Security posture (NFR-5)

Phase 7 security pass. Scope: secret handling, authentication on every entry point, service-account
least privilege, and log hygiene. This documents the posture and the fixes made in this phase.

## Secrets — all in Secret Manager

No secret is committed or passed as a plaintext Cloud Run env var. Every secret is a
`google_secret_manager_secret` injected into the container as an env var via `value_source.secret_key_ref`
(`infra/secrets.tf`, `infra/cloudrun.tf`):

| Secret | Secret Manager id | Consumed as |
|---|---|---|
| Webhook bearer token | `lolae-webhook-token` | `LOLAE_WEBHOOK_TOKEN` |
| DB password | `lolae-db-password` | datasource URL |
| Integration credential AES key | `lolae-token-encryption-key` | `LOLAE_TOKEN_ENCRYPTION_KEY` |
| Meet OAuth client secret | `lolae-meet-oauth-client-secret` | `LOLAE_MEET_OAUTH_CLIENT_SECRET` |
| Meet refresh-token AES key | `lolae-meet-token-key` | `LOLAE_MEET_TOKEN_KEY` |

- **Multi-tenant SaaS (Phase 8):** Slack bot tokens and Jira API tokens are **per-tenant** — each user
  connects their own from Settings. They are **encrypted at rest** (`SecretCipher`, AES-256-GCM,
  `lolae-token-encryption-key`) before being stored in Postgres (`slack_connections`/`jira_connections`)
  and are **never returned to the client** (write-only; `status` endpoints omit them). There are no global
  Jira/Slack token secrets anymore. (The old `lolae-jira-token`/`lolae-slack-token` secrets are superseded.)
- Per-user Google **refresh tokens are encrypted at rest** (`TokenCipher`, AES-256-GCM) before they are
  stored in Postgres; the key lives only in Secret Manager.
- Secrets have **no YAML default on purpose** — a missing one fails the app at startup rather than
  silently pointing at another environment (see `application.yaml`).
- The runtime service account is granted `roles/secretmanager.secretAccessor` **per secret**, never
  project-wide.

## Authentication on every entry point

- **User-facing endpoints** require a verified Google Identity Platform ID token
  (`GipAuthenticationFilter` → `FirebaseAuth.verifyIdToken`); protected lookups scope the query to the
  caller (`findByIdAnd…`) rather than fetching then comparing in Java.
- **Email verification is enforced server-side** (Phase 8): a token whose sign-in provider is `password`
  but whose email is unverified is treated as unauthenticated (→ 401), so the verification gate holds even
  if the browser flow is bypassed (`VerifiedEmailPolicy`). Federated providers (Google) are accepted — they
  already vouch for the address.
- **Transcript webhook** (`POST /v1/transcripts`) authenticates a machine caller with its own bearer
  token, compared in **constant time** (`MessageDigest.isEqual`) and **fail-closed** when the expected
  token is blank (`WebhookAuthFilter`).
- **Meet OAuth callback** (`GET /v1/integrations/meet/callback`) is `permitAll` at the filter chain
  because Google's redirect carries no bearer token; it is authenticated instead by an **HMAC-signed
  `state`** (`OAuthStateCodec`), which is tamper-evident.
- Sessions are stateless; CSRF is disabled because there is no cookie session to protect (bearer tokens
  only).

## Fixes made in this phase

- **CORS pinned in production.** The API previously sent `Access-Control-Allow-Origin` for *any* origin
  with credentials allowed. CORS is now configurable (`lolae.cors.allowed-origins`); production pins the
  UI origin (`https://lolae.yafetberhanu.com`), so a credentialed cross-origin request from an arbitrary
  site is refused. Local keeps the permissive `*` default for demo convenience.
- **Least-privilege Pub/Sub.** The runtime service account held `roles/pubsub.editor` (create/delete
  topics and subscriptions project-wide). In production it only publishes to and pulls from
  Terraform-owned topics/subscriptions (auto-provision is off, so it never creates them), so the grant is
  narrowed to `roles/pubsub.publisher` + `roles/pubsub.subscriber`.

## Runtime service account (`lolae-api`) — least privilege

| Role | Why | Scope |
|---|---|---|
| `roles/cloudsql.client` | connect to Cloud SQL | project |
| `roles/pubsub.publisher` | publish pipeline events | project |
| `roles/pubsub.subscriber` | pull pipeline events | project |
| `roles/aiplatform.user` | Vertex Gemini calls | project |
| `roles/firebaseauth.viewer` | verify ID tokens | project |
| `roles/storage.objectAdmin` | read/write transcripts | **transcripts bucket only** |
| `roles/secretmanager.secretAccessor` | read secrets | **per secret** |

No `owner`/`editor`; no admin roles. CI/CD identities are separate (`lolae-gha-deployer`,
`lolae-cloudbuild`) and cannot read application secrets.

## Log hygiene — no transcript content in logs (NFR-5)

- The pipeline logs **ids and outcomes only** (`run=`, `agent=`, `step=`, ticket keys, counts). Raw
  transcripts are never logged; they live in GCS and Postgres stores only the URI + hash.
- The structured Cloud Logging formatter (`GoogleCloudLoggingFormatter`) emits `severity`, `message`,
  and the MDC correlation fields (`run`/`agent`/`tenant`) — all ids, never transcript text.
- 5xx responses return a generic RFC 7807 `ProblemDetail`; the real cause is logged server-side only
  (`GlobalExceptionHandler`).

## Known follow-ups (non-blocking)

- **Read APIs are not yet tenant-scoped.** The Meet write-path carries `tenant_id`, but the prospect/run
  list endpoints are not yet scoped per tenant — tracked as the multi-tenant isolation follow-up in the
  implementation plan. Acceptable for the single-tenant demo; required before real multi-customer use.
