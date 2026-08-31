# Lolae infrastructure (Terraform)

All Lolae cloud infrastructure is provisioned here - no console-clicked resources (D6). Two
environments (D7): **local** (Docker Compose; only its GCS bucket is cloud, D10) and **production**
(the full stack in project `lolae-506710`).

## Layout

| File | Provisions |
|---|---|
| `main.tf` | Providers + required API enablement |
| `storage.tf` | Per-environment transcripts bucket (always created) |
| `pubsub.tf` | Topics `transcripts.received`, `prep.tick`; pull subscription |
| `cloudsql.tf` | Cloud SQL Postgres 16 (pgvector via Flyway) |
| `secrets.tf` | Secret Manager entries (webhook token, db password, encryption keys, Meet OAuth secret) |
| `identity_platform.tf` | Google Identity Platform config (D8) |
| `iam.tf` | Runtime service account + least-privilege bindings |
| `cloudrun.tf` | The `lolae-api` Cloud Run service (HTTP + Pub/Sub subscriber) |
| `cloudrun_ui.tf` | The `lolae-ui` Cloud Run service (Nuxt SPA) |
| `scheduler.tf` | Cloud Scheduler daily prep tick (FR-6.1) |
| `artifact_registry.tf` | Docker repository for the `api` and `ui` images |
| `cicd.tf` | Cloud Build CD: GitHub connection, build SA, manual deploy trigger, WIF for GitHub Actions |

`provision_compute=false` (local) creates only the bucket; `true` (production) creates everything.

### State isolation (workspaces)

The two environments must not share Terraform state. We use workspaces: the **`default`** workspace
holds the **local** environment (its only resource is the bucket); a **`production`** workspace holds
the full production stack. Always `terraform workspace select` the right one before planning or
applying, so a local apply can never touch production resources and vice versa.

## Apply

Authenticate first:

```bash
gcloud auth application-default login
gcloud config set project lolae-506710
```

**Local bucket only** (default workspace):

```bash
cd infra
terraform init
terraform workspace select default
terraform apply -var-file=environments/local.tfvars
```

**Production** (production workspace). **Infra** is applied locally so production secrets and Terraform
state stay off GitHub; **the image is built, pushed, and deployed by Cloud Build** ([`cloudbuild.yaml`](../cloudbuild.yaml)).
On a push to `main`, GitHub Actions CI re-runs the Gradle tests and - only if they pass - invokes the
manual `lolae-deploy-main` trigger over keyless Workload Identity Federation; CD itself is build +
deploy only.

*One-time setup:*

```bash
cd infra
terraform init
terraform workspace select production || terraform workspace new production

# 1. Bootstrap the registry, APIs, and the Cloud Build GitHub App so a connection can be created.
terraform apply -var-file=environments/production.tfvars \
  -target=google_project_service.services \
  -target=google_artifact_registry_repository.lolae
#    Then install the Cloud Build GitHub App on the repo and grab its installation id + a classic PAT
#    (`repo` scope):  Console → Cloud Build → Repositories (2nd gen) → Create host connection.
#    The installation URL ends in .../installations/<INSTALLATION_ID>.

# 2. First full apply. github_pat + github_app_installation_id switch the CD block on; db_password &
#    webhook_token are supplied here (never committed). container_image seeds the service; CD owns the
#    image after this (Cloud Run ignore_changes on image).
terraform apply -var-file=environments/production.tfvars \
  -var="container_image=<any pushed IMAGE_URI, or a placeholder for the first create>" \
  -var="db_password=<generated>" \
  -var="webhook_token=<generated>" \
  -var="github_pat=<classic PAT, repo scope>" \
  -var="github_app_installation_id=<installation id from step 1>"

# 3. Authorize the connection once in the Console (the only non-code step): Cloud Build → Repositories
#    → the `github` connection → complete the OAuth grant. Confirm it went green:
terraform output cloudbuild_connection   # resource name of the connection to authorize

# 4. Wire GitHub Actions to GCP (keyless, WIF). Copy these two outputs into the repo's Actions
#    *variables* (GitHub → Settings → Secrets and variables → Actions → Variables), not secrets -
#    neither value is sensitive:
terraform output gha_workload_identity_provider   # → repo variable GCP_WORKLOAD_IDENTITY_PROVIDER
terraform output gha_deployer_sa                  # → repo variable GCP_DEPLOYER_SA
```

*Thereafter:*

- **Ship a new image:** push to `main`. GitHub Actions CI ([`../.github/workflows/ci.yml`](../.github/workflows/ci.yml))
  runs `./gradlew build` and, only if tests pass, invokes the `lolae-deploy-main` trigger, which runs
  [`cloudbuild.yaml`](../cloudbuild.yaml): build → push → `gcloud run services update --image`. No local
  step.
- **Deploy the api and ui independently.** CI picks a target from the changed paths - a push that only
  touches `api/` rolls out just the api, one that only touches `ui/` rolls out just the ui, and a shared
  change (infra, `cloudbuild.yaml`, workflows, docs) deploys both. To force a single service, run the
  workflow manually: **Actions → CI → Run workflow** (on `main`) and pick `deploy_target` = `api` or
  `ui`. Under the hood this is the `_DEPLOY_TARGET` substitution (`all` | `api` | `ui`) on the build.
  (To deploy a specific commit by hand: `gcloud builds triggers run lolae-deploy-main --sha=<commit>
  --region=us-central1 --substitutions=_DEPLOY_TARGET=api` - drop the last flag for both.)
- **Change infra** (env, secrets, tiers, IAM): edit `.tf` and re-run the full apply from step 2 (keep
  the same `-var`s). The running image is preserved (ignored).

> Remote state: create a `lolae-506710-tfstate` bucket once, then uncomment the `backend "gcs"`
> block in `versions.tf` and re-run `terraform init`.
