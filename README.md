# Lolae

Lolae is an autonomous post-meeting agent fleet for sales teams. You give it a finished sales-call
transcript; it updates your CRM, grooms your Jira backlog, and posts a team briefing to Slack - with no
human in the loop except when it genuinely cannot identify a prospect, or when a CRM change needs your
approval. The meeting summary is the least interesting output - **the actions are the product.**

Lolae is a multi-tenant SaaS: anyone can sign up, connect their own Google Meet, Jira, Slack, and
HubSpot, and have their meetings drive their own tools.

## What it does

A finished transcript can arrive three ways:

- **Google Meet** - after you connect your Google account, Lolae is notified when a call transcript is
  ready and ingests it automatically.
- **Web upload** - paste text or upload a `.txt`/`.vtt` file in the app.
- **Webhook** - any system can `POST /v1/transcripts` with a bearer token.

However it arrives, the transcript is stored, queued, and run through a fleet of specialist agents:

| Agent | What it does |
|---|---|
| **Analyst** | Turns the transcript into structured data - participants, topics, objections, feature requests, commitments, action items - each backed by a verbatim quote. |
| **Researcher** | Runs Google-Search-grounded research on the prospect's company; only sourced facts enter the profile. |
| **Memory** | Merges the call into the prospect's profile and computes what changed since prior calls (objections resolved, commitments kept, stage progression). |
| **Backlog** | Files feature requests as Jira tickets - commenting on an existing ticket when the ask is a duplicate instead of creating a new one. |
| **Briefing** | Posts one skimmable Slack briefing per call: deal health, what's new, deltas, action items, linked Jira tickets, and next steps. |
| **CRM sync** | Resolves the HubSpot contact/company and *proposes* a summary update, field fills, a lifecycle-stage advance, and follow-up tasks - held for your approval, never written automatically. |
| **Prep** | On a schedule, posts pre-call prep briefs and cross-prospect demand signals ("3 prospects now want SSO"). |

If one agent fails, it is skipped and logged and the run still completes - the briefing notes what could
not be done. Re-processing the same transcript never produces duplicate tickets or posts. A dry-run mode
records what *would* happen without making any external call.

## Repository layout

```
api/     Spring Boot 4 (Java 21) - ingestion, the agent fleet, and the read/upload API
ui/      Nuxt 4 single-page app - sign-in, prospects, runs, upload, CRM review, settings
infra/   Terraform - all Google Cloud infrastructure
docs/    Product overview, architecture, and security
```

- **What the user experiences:** [docs/USER_STORY.md](docs/USER_STORY.md)
- **How the system works:** [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- **Security:** [docs/SECURITY.md](docs/SECURITY.md)

## Architecture at a glance

```mermaid
flowchart LR
    classDef source fill:#e0f2fe,stroke:#0284c7,color:#0c4a6e;
    classDef compute fill:#dcfce7,stroke:#16a34a,color:#14532d;
    classDef data fill:#fef3c7,stroke:#d97706,color:#78350f;
    classDef ai fill:#ede9fe,stroke:#7c3aed,color:#4c1d95;
    classDef ext fill:#f8fafc,stroke:#64748b,color:#334155;

    subgraph IN["① A transcript arrives"]
        direction TB
        MEET[Google Meet]
        UI[Web upload]
        WH[Webhook]
    end

    API[["② lolae-api<br/>stores, queues, and<br/>runs the agents"]]

    subgraph FLEET["③ Agents do the work"]
        direction TB
        A1[Analyst] --> A2[Researcher] --> A3[Memory] --> A4[Backlog] --> A5[Briefing] --> CRMS[CRM sync]
    end

    subgraph OUT["④ Your tools are updated"]
        direction TB
        JIRA[Jira tickets]
        SLACK[Slack briefing]
        HUB[HubSpot record]
    end

    VAI[Gemini 3.5 Flash<br/>on Vertex AI]
    DB[(Cloud SQL<br/>+ Cloud Storage)]

    MEET & UI & WH --> API
    API --> A1
    A1 & A2 & A4 & CRMS -.->|model| VAI
    A4 --> JIRA
    A5 --> SLACK
    CRMS --> HUB
    A1 & A3 & A4 & CRMS --> DB

    class MEET,UI,WH source;
    class API,A1,A2,A3,A4,A5,CRMS compute;
    class DB data;
    class VAI ai;
    class JIRA,SLACK,HUB ext;
```

Read it left to right: a transcript comes in ①, the backend stores and queues it ②, the agents process
it ③, and your Jira, Slack, and HubSpot are updated ④. The full diagram - the two Cloud Run services,
how integrations plug in, and the data model - is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Run locally

Lolae runs on Docker Compose. Raw transcripts are always stored in Google Cloud Storage (there is no
local file storage), so you need a Google Cloud project and credentials even for local development.

**Prerequisites:** [Docker](https://docs.docker.com/get-docker/), the
[`gcloud` CLI](https://cloud.google.com/sdk/docs/install), and - only if you want to run the API from
your IDE instead of a container - JDK 21.

1. **Sign in to Google Cloud and create the transcripts bucket** (one-time):

   ```bash
   gcloud auth application-default login
   gcloud config set project lolae-506710
   cd infra && terraform init && terraform apply -var-file=environments/local.tfvars && cd ..
   ```

2. **Create your environment file:**

   ```bash
   cp .env.example .env
   ```

   The defaults run the AI offline with canned responses and use no-op adapters for Jira/Slack/HubSpot,
   so nothing external is called. Set `LOLAE_AI_PROVIDER=vertex` to use real Gemini.

3. **Start everything:**

   ```bash
   docker compose --profile app up -d --build
   ```

   - Web app → http://localhost:3000
   - API → http://localhost:8080 (interactive API docs at `/swagger-ui.html`)

   To run only the database and message queue in containers and start the API yourself:

   ```bash
   docker compose up -d
   cd api && ./gradlew bootRun --args='--spring.profiles.active=local'
   ```

4. **Try it:**

   ```bash
   # Submit a transcript
   curl -sS -XPOST http://localhost:8080/v1/transcripts \
     -H 'Authorization: Bearer local-dev-token' \
     -H 'Content-Type: application/json' \
     -d '{"content": "Rep: thanks for the call. Prospect: we need SSO before we sign."}'
   # → 202 {"runId":"..."}

   # Read the result back (sign-in is disabled locally)
   curl -sS http://localhost:8080/v1/runs/<runId>
   ```

   Sample transcripts are in [docs/demo/](docs/demo/). Submitting the same transcript twice returns the
   same run and does not process it again.

### Run the tests

```bash
cd api && ./gradlew build          # backend (uses Docker for a throwaway Postgres)
cd ui && npm ci && npm run lint && npm run typecheck && npm run build   # frontend
```

The backend tests mock all Google Cloud calls and run the AI on canned responses, so no cloud project is
touched.

## Run on Google Cloud

All infrastructure is defined in Terraform under `infra/`. Two Cloud Run services are deployed:
`lolae-api` (the backend) and `lolae-ui` (the web app).

1. **Provision the infrastructure** (one-time):

   ```bash
   cd infra
   terraform init
   terraform workspace select production || terraform workspace new production
   terraform apply -var-file=environments/production.tfvars \
     -var="db_password=<generated>" \
     -var="webhook_token=<generated>" \
     -var="container_image=<placeholder-or-image-uri>"
   ```

   This creates the database, message queue, storage bucket, secrets, user sign-in, scheduler, a
   least-privilege service account, and both Cloud Run services. The complete first-time setup -
   including the GitHub connection used for automated deploys - is in [infra/README.md](infra/README.md).

2. **Deploy.** Pushing to `main` runs the tests and, only if they pass, builds each image and rolls it
   out to Cloud Run. The backend and web app deploy independently based on which files changed. Details
   are in [infra/README.md](infra/README.md).

3. **Connect your tools.** Sign in to the web app and connect Google Meet, Jira, Slack, and HubSpot from
   **Settings**. Each customer's credentials are encrypted and their meetings drive only their own tools.

Secrets (database password, webhook token, encryption keys, OAuth secret) are stored in Secret Manager
and injected into Cloud Run at runtime. See [docs/SECURITY.md](docs/SECURITY.md).
