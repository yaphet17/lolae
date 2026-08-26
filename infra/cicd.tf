# CD is Cloud Build: a trigger watches `main` and runs `cloudbuild.yaml` (build image → push to
# Artifact Registry → `gcloud run services update`) as the dedicated `lolae-cloudbuild` SA, which can do
# nothing but write images and roll Cloud Run revisions. Cloud Build pulls source over a 2nd-gen GitHub
# connection (`cloudbuildv2`), authenticated with a GitHub PAT in Secret Manager.
#
# Two values are supplied out-of-band for a production apply (like db_password), because they come from
# a one-time GitHub-side handshake — see infra/README.md:
#   - var.github_pat                  (a PAT with `repo` scope, stored in Secret Manager)
#   - var.github_app_installation_id  (the Cloud Build GitHub App installation id)
# Until both are set the whole CD block is skipped, so `terraform plan` stays clean before bootstrap.
locals {
  enable_cloudbuild = var.provision_compute && var.github_pat != "" && var.github_app_installation_id > 0
}

data "google_project" "this" {}

# ---- GitHub connection (2nd-gen) -------------------------------------------------------------------

# The GitHub PAT the connection uses to read the repo. Value supplied at apply time, never committed.
resource "google_secret_manager_secret" "github_pat" {
  count     = local.enable_cloudbuild ? 1 : 0
  secret_id = "lolae-github-pat"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "github_pat" {
  count       = local.enable_cloudbuild ? 1 : 0
  secret      = google_secret_manager_secret.github_pat[0].id
  secret_data = var.github_pat
}

# Cloud Build's own service agent (created with the API) must read the PAT to drive the connection.
resource "google_project_service_identity" "cloudbuild" {
  provider = google-beta
  count    = local.enable_cloudbuild ? 1 : 0
  service  = "cloudbuild.googleapis.com"
}

resource "google_secret_manager_secret_iam_member" "cloudbuild_pat_accessor" {
  count     = local.enable_cloudbuild ? 1 : 0
  secret_id = google_secret_manager_secret.github_pat[0].id
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_project_service_identity.cloudbuild[0].email}"
}

resource "google_cloudbuildv2_connection" "github" {
  count    = local.enable_cloudbuild ? 1 : 0
  location = var.region
  name     = "github"

  github_config {
    app_installation_id = var.github_app_installation_id
    authorizer_credential {
      oauth_token_secret_version = google_secret_manager_secret_version.github_pat[0].id
    }
  }

  depends_on = [google_secret_manager_secret_iam_member.cloudbuild_pat_accessor]
}

resource "google_cloudbuildv2_repository" "lolae" {
  count             = local.enable_cloudbuild ? 1 : 0
  location          = var.region
  name              = "lolae"
  parent_connection = google_cloudbuildv2_connection.github[0].id
  remote_uri        = "https://github.com/${var.github_repository}.git"
}

# ---- Build service account (least privilege) -------------------------------------------------------

resource "google_service_account" "cloudbuild" {
  count        = local.enable_cloudbuild ? 1 : 0
  account_id   = "lolae-cloudbuild"
  display_name = "Lolae Cloud Build deployer"
}

# Push/pull images.
resource "google_project_iam_member" "cloudbuild_ar_writer" {
  count   = local.enable_cloudbuild ? 1 : 0
  project = var.project_id
  role    = "roles/artifactregistry.writer"
  member  = "serviceAccount:${google_service_account.cloudbuild[0].email}"
}

# Roll new Cloud Run revisions (the `gcloud run services update --image` step).
resource "google_project_iam_member" "cloudbuild_run_developer" {
  count   = local.enable_cloudbuild ? 1 : 0
  project = var.project_id
  role    = "roles/run.developer"
  member  = "serviceAccount:${google_service_account.cloudbuild[0].email}"
}

# A user-specified build SA must write its own build logs (CLOUD_LOGGING_ONLY in cloudbuild.yaml).
resource "google_project_iam_member" "cloudbuild_log_writer" {
  count   = local.enable_cloudbuild ? 1 : 0
  project = var.project_id
  role    = "roles/logging.logWriter"
  member  = "serviceAccount:${google_service_account.cloudbuild[0].email}"
}

# A revision runs as the runtime SA, so the build SA must be allowed to act as it.
resource "google_service_account_iam_member" "cloudbuild_actas_runtime" {
  count              = local.enable_cloudbuild ? 1 : 0
  service_account_id = google_service_account.runtime[0].name
  role               = "roles/iam.serviceAccountUser"
  member             = "serviceAccount:${google_service_account.cloudbuild[0].email}"
}

# The trigger runs builds *as* the build SA, so the Cloud Build service agent must act as it.
resource "google_service_account_iam_member" "cloudbuild_agent_actas_build_sa" {
  count              = local.enable_cloudbuild ? 1 : 0
  service_account_id = google_service_account.cloudbuild[0].name
  role               = "roles/iam.serviceAccountUser"
  member             = "serviceAccount:${google_project_service_identity.cloudbuild[0].email}"
}

# ---- Trigger: push to main → build + deploy --------------------------------------------------------

resource "google_cloudbuild_trigger" "deploy_main" {
  count           = local.enable_cloudbuild ? 1 : 0
  location        = var.region
  name            = "lolae-deploy-main"
  description     = "Build the api image and roll it out to Cloud Run on push to main."
  service_account = google_service_account.cloudbuild[0].id
  filename        = "cloudbuild.yaml"

  repository_event_config {
    repository = google_cloudbuildv2_repository.lolae[0].id
    push {
      branch = "^main$"
    }
  }

  depends_on = [
    google_project_iam_member.cloudbuild_log_writer,
    google_service_account_iam_member.cloudbuild_agent_actas_build_sa,
  ]
}
