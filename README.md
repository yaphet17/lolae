# Lolae

Autonomous post-meeting agent fleet for sales teams — a hackathon MVP for the *All Things Agentic*
Taskmaster track. A finished sales-call transcript goes in; updated CRM state, a groomed backlog, and
a team briefing come out. **The meeting summary is the least interesting output — the actions are the
product.**

- **What & why:** [docs/USER_STORY.md](docs/USER_STORY.md) (north star), [docs/SRS.md](docs/SRS.md)
  (requirements).
- **When & how it's built:** [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md) — the source of
  truth for phases and decisions (D1–D10).

## Repository layout

```
api/     Spring Boot 4 (Java 21) — ingestion + agent fleet + read/upload API
ui/      Nuxt 4 SPA — login, prospects, runs, upload, pending-mapping, settings
infra/   Terraform — Cloud Run, Pub/Sub, Cloud SQL, GCS, Secret Manager, Identity Platform
docs/    SRS, user story, implementation plan, architecture, security, demo script
```

## What it does

A finished sales-call transcript — from a **Google Meet** call (per-user OAuth → Workspace Events),
a **web upload/paste**, or the **webhook** — flows through one asynchronous pipeline: stored in GCS,
published to Pub/Sub, and run through the deterministic agent fleet (A0 orchestrator):

1. **A1 Analyst** — transcript → structured `CallAnalysis` (every claim carries a verbatim quote).
2. **A2 Researcher** — Search-grounded company research, zero unsourced claims.
3. **A3 Memory** — merges the call into the prospect profile and computes deltas vs. prior calls.
4. **A4 Backlog** — dedup-aware Jira grooming (pgvector shortlist + conservative model judgment).
5. **A5 Briefing** — one Slack briefing per run, including "what could not be done".
6. **A6 Prep** (scheduled) — prep briefs + cross-prospect demand signals ("3 prospects now want SSO").

One failing agent is skipped-and-logged, never fatal (NFR-3); the action ledger makes redelivery a
no-op (NFR-2); `DRY_RUN` records simulated actions without any external call.

- **Architecture (as built):** [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- **Security posture:** [docs/SECURITY.md](docs/SECURITY.md)
- **Demo script (SRS §10):** [docs/DEMO_SCRIPT.md](docs/DEMO_SCRIPT.md)

## Run locally

Prerequisites: JDK 21, Docker, and `gcloud` with application default credentials
(`gcloud auth application-default login`) — real GCS is used even locally (D10).

1. **Provision the local transcripts bucket** (one-time, real GCS per D10):

   ```bash
   cd infra && terraform init && terraform apply -var-file=environments/local.tfvars
   ```

   This creates `lolae-506710-transcripts-local`.

2. **Start local dependencies** (Postgres + pgvector, Pub/Sub emulator):

   ```bash
   docker compose up -d
   ```

3. **Run the API** with the `local` profile:

   ```bash
   cd api && ./gradlew bootRun --args='--spring.profiles.active=local'
   ```

4. **Exercise the pipeline:**

   ```bash
   # Submit a transcript (machine bearer token — local default is `local-dev-token`)
   curl -sS -XPOST http://localhost:8080/v1/transcripts \
     -H 'Authorization: Bearer local-dev-token' \
     -H 'Content-Type: application/json' \
     -d '{"content": "Rep: thanks for the call. Prospect: we need SSO before we sign."}'
   # → 202 {"runId":"..."}

   # Check the run (user endpoints are open locally: lolae.auth.enabled=false)
   curl -sS http://localhost:8080/v1/runs/<runId>
   # → status COMPLETED with a per-step action ledger (ANALYST … BRIEFING)
   ```

   Re-POSTing the same transcript returns the same `runId` and creates no second run (FR-1.6).

## Test

```bash
cd api && ./gradlew build
```

Integration tests use Testcontainers (Docker required); GCS and Pub/Sub are mocked, so no cloud
project is touched.

## Deploy (production)

Terraform owns all infrastructure — see [infra/README.md](infra/README.md). GitHub Actions CI builds
and tests every PR. On a push to `main` (the production branch) CI runs the Gradle build/tests again
and, **only if they pass**, invokes **Cloud Build** ([cloudbuild.yaml](cloudbuild.yaml)) — via keyless
Workload Identity Federation — to build the image, push it to Artifact Registry, and roll it out to
Cloud Run. Deploy is gated on green tests, so a broken `main` never ships. Infra itself is applied
locally with `terraform apply`.
