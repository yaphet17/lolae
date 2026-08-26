# Lolae infrastructure (Terraform)

All Lolae cloud infrastructure is provisioned here — no console-clicked resources (D6). Two
environments (D7): **local** (Docker Compose; only its GCS bucket is cloud, D10) and **production**
(the full stack in project `lolae-506710`).

## Layout

| File | Provisions |
|---|---|
| `main.tf` | Providers + required API enablement |
| `storage.tf` | Per-environment transcripts bucket (always created) |
| `pubsub.tf` | Topics `transcripts.received`, `prep.tick`; pull subscription |
| `cloudsql.tf` | Cloud SQL Postgres 16 (pgvector via Flyway) |
| `secrets.tf` | Secret Manager entries (webhook token, db password) |
| `identity_platform.tf` | Google Identity Platform config (D8) |
| `iam.tf` | Runtime service account + least-privilege bindings |
| `cloudrun.tf` | The single Cloud Run service (D2) |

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
state stay off GitHub; **the image is built, pushed, and deployed by GitHub Actions** (Workload
Identity Federation, no keys) on push to `main` or manual dispatch.

*One-time setup:*

```bash
cd infra
terraform init
terraform workspace select production || terraform workspace new production

# 1. Bootstrap: APIs, Artifact Registry repo, and the WIF pool + deployer SA (image push + deploy).
terraform apply -var-file=environments/production.tfvars \
  -target=google_project_service.services \
  -target=google_artifact_registry_repository.lolae \
  -target=google_iam_workload_identity_pool_provider.github \
  -target=google_service_account.deployer \
  -target=google_project_iam_member.deployer_ar_writer \
  -target=google_project_iam_member.deployer_run_developer \
  -target=google_service_account_iam_member.deployer_wif \
  -target=google_service_account_iam_member.deployer_actas_runtime

# 2. Wire GitHub Actions to those identities (one time).
gh variable set GCP_WORKLOAD_IDENTITY_PROVIDER -b "$(terraform output -raw wif_provider)"
gh variable set GCP_DEPLOY_SA                 -b "$(terraform output -raw deployer_sa)"

# 3. First full apply (db password & webhook token supplied here, never committed). container_image
#    seeds the service; CI owns the image after this (Cloud Run ignore_changes on image).
terraform apply -var-file=environments/production.tfvars \
  -var="container_image=<any pushed IMAGE_URI, e.g. from a manual workflow run>" \
  -var="db_password=<generated>" \
  -var="webhook_token=<generated>"
```

*Thereafter:*

- **Ship a new image:** push to `main` (or `gh workflow run deploy.yml --ref <branch>`). The
  [deploy workflow](../.github/workflows/deploy.yml) builds → pushes → `gcloud run services update
  --image`. No local step.
- **Change infra** (env, secrets, tiers, IAM): edit `.tf` and re-run the full apply from step 3. The
  running image is preserved (ignored).

The [build-image workflow](../.github/workflows/build-image.yml) builds and pushes the image on every
push to `main`/`dev` (or manual dispatch); it never runs Terraform.

> Remote state: create a `lolae-506710-tfstate` bucket once, then uncomment the `backend "gcs"`
> block in `versions.tf` and re-run `terraform init`.
