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

**Production** (production workspace) — three steps, because the Cloud Run service needs the image to
already exist while the Artifact Registry repo that holds it is itself Terraform-managed:

```bash
cd infra
terraform init
terraform workspace select production || terraform workspace new production

# 1. Bootstrap: enable APIs + create the Artifact Registry repo.
terraform apply -var-file=environments/production.tfvars \
  -target=google_project_service.services \
  -target=google_artifact_registry_repository.lolae

# 2. Build & push the image.
gcloud auth configure-docker us-central1-docker.pkg.dev --quiet
IMAGE=us-central1-docker.pkg.dev/lolae-506710/lolae/api:$(git rev-parse --short HEAD)
( cd ../api && docker build -t "$IMAGE" . && docker push "$IMAGE" )

# 3. Full apply (db password & webhook token supplied here, never committed).
terraform apply -var-file=environments/production.tfvars \
  -var="container_image=$IMAGE" \
  -var="db_password=<generated>" \
  -var="webhook_token=<generated>"
```

The GitHub Actions [deploy workflow](../.github/workflows/deploy.yml) runs these same three steps on
a push to `main`.

> Remote state: create a `lolae-506710-tfstate` bucket once, then uncomment the `backend "gcs"`
> block in `versions.tf` and re-run `terraform init`.
