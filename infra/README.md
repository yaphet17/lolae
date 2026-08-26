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

## Apply

Authenticate first:

```bash
gcloud auth application-default login
gcloud config set project lolae-506710
```

**Local bucket only:**

```bash
cd infra
terraform init
terraform apply -var-file=environments/local.tfvars
```

**Production** (image, db password, and webhook token supplied at apply time — never committed):

```bash
cd infra
terraform init
terraform apply \
  -var-file=environments/production.tfvars \
  -var="container_image=us-central1-docker.pkg.dev/lolae-506710/lolae/api:<tag>" \
  -var="db_password=<generated>" \
  -var="webhook_token=<generated>"
```

> Remote state: create a `lolae-506710-tfstate` bucket once, then uncomment the `backend "gcs"`
> block in `versions.tf` and re-run `terraform init`.
