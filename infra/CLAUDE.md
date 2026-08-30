# Project

Terraform infrastructure for Lolae (hackathon MVP). Provisions the GCP footprint for the `api`
service — Cloud Run, Cloud SQL (Postgres + pgvector), Pub/Sub, GCS, Secret Manager, Identity
Platform, Cloud Scheduler — plus the CI/CD identities. Scope and decisions live in
`../docs/IMPLEMENTATION_PLAN.md` (source of truth); GCP project is **Lolae / `lolae-506710`**.

# Environments and state

- Exactly two environments (D7): **local** (Docker Compose; only its GCS bucket is Terraform-managed,
  D10) and **production** (`lolae-506710`).
- **State is isolated with Terraform workspaces**: the `default` workspace holds **local**, a
  `production` workspace holds the full production stack. **Always `terraform workspace select` the
  right one before plan/apply** — a local apply must never touch production resources or vice versa.
- `provision_compute=false` (local) creates only the bucket; `true` (production) creates everything.
- `var-file`s live in `environments/` (`local.tfvars`, `production.tfvars`).

# Deploy flow

- **Infra** is applied **locally** with `terraform apply` (production secrets and Terraform state stay
  off GitHub). See `README.md` for the exact commands.
- **The image** is built, pushed, and rolled out by **Cloud Build** (`../cloudbuild.yaml`, run by the
  `lolae-deploy-main` trigger). The trigger is **manual (API-invoked), not push**: on a push to `main`,
  GitHub Actions CI (`../.github/workflows/ci.yml`) re-runs the Gradle tests and only invokes the
  trigger (`gcloud builds triggers run lolae-deploy-main --sha=<commit>`) once they pass — so **deploy
  is gated on green tests**. The api and ui deploy **independently**: CI infers a `_DEPLOY_TARGET`
  (`all` | `api` | `ui`) from the changed paths (a shared change — infra, `cloudbuild.yaml`, workflows,
  docs — deploys both), and a manual `workflow_dispatch` can force one; each `cloudbuild.yaml` step is
  guarded by that target, so an unselected service is never rebuilt or rolled. Actions authenticates
  keyless via **Workload Identity Federation** (pool
  `github-actions-cd`, provider `github`) impersonating the `lolae-gha-deployer` SA; that SA can only start
  builds and actAs the build SA (no stored key). The trigger itself still runs as the dedicated
  `lolae-cloudbuild` SA; its deploy step is a surgical `gcloud run services update --image`, so **CD
  owns the running image** — the Cloud Run resource has `ignore_changes = [image]` so a later local
  apply won't revert it.
- Cloud Build reaches GitHub over a **2nd-gen connection** (`cloudbuildv2`): a GitHub PAT in Secret
  Manager (`var.github_pat`) plus the Cloud Build GitHub App installation id (`var.github_app_installation_id`).
  Both are supplied out-of-band at apply time (like `db_password`); until both are set,
  `local.enable_cloudbuild` is false and the whole CD block is skipped, so plans stay clean. Authorizing
  the connection is a **one-time console step** — that GitHub handshake is the only thing not in code.
- **Gotcha (Cloud Build service agent):** the identity a v2 connection uses to read the PAT is the
  Cloud Build **service agent** `service-<project_number>@gcp-sa-cloudbuild.iam.gserviceaccount.com`,
  NOT the legacy build SA `<project_number>@cloudbuild.gserviceaccount.com` that
  `google_project_service_identity("cloudbuild.googleapis.com")` returns. Grant `secretAccessor` to the
  agent (built via `local.cloudbuild_agent`); the legacy SA yields `permission_denied` at connection
  create. A per-secret grant to that agent also propagates slowly, so a `time_sleep` gates the
  connection behind the grant.
- No console-clicked *resources*. Everything is code here or a documented one-time import/handshake.

# Conventions

- Keep variables in `variables.tf`, outputs in `outputs.tf`, providers/APIs in `main.tf`; one concern
  per file (`cloudrun.tf`, `cloudsql.tf`, `pubsub.tf`, `iam.tf`, `secrets.tf`, `storage.tf`,
  `identity_platform.tf`, `artifact_registry.tf`, `cicd.tf`).
- Secrets are **never** committed — `db_password`/`webhook_token` are supplied at apply time and stored
  in Secret Manager; their variables have no real default.
- Gate production-only resources with `count = var.provision_compute ? 1 : 0` and reference them as
  `resource.name[0]`.
- Run `terraform fmt -recursive` and `terraform validate` before committing.

# Workflow and change discipline

- Understand scope and acceptance criteria before changing infra; resolve ambiguity first. One phase =
  one PR (`../docs/IMPLEMENTATION_PLAN.md`).
- `dev` is the integration branch (D7, revised): branch off `dev` with a short descriptive name and
  open PRs against `dev` with a clear title and a body covering the change and how it was tested.
  `main` is production and moves only on a deliberate release; both `dev` and `main` must stay
  deployable.
- Keep commits small and easy to review. Do not reformat unrelated files or rename/move resources
  unless explicitly requested.
- Do not add Claude (or any AI assistant) as a co-author: no `Co-Authored-By: Claude ...` trailer, no
  "Generated with Claude Code" footer.

# Maintaining this file

When you learn something new about the infra — a convention, a gotcha, a correction — update this
file. Keep it concise: rules, invariants, and non-obvious gotchas, not narrative that restates the
`.tf` files.
