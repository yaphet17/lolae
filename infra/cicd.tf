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

  # The identity a 2nd-gen connection uses to read the PAT is the Cloud Build **service agent**
  # (`service-<num>@gcp-sa-cloudbuild…`), NOT the legacy build SA (`<num>@cloudbuild.gserviceaccount.com`)
  # that `google_project_service_identity("cloudbuild.googleapis.com")` returns — granting the latter
  # yields a `permission_denied` on the secret at connection create. Build the agent email directly.
  cloudbuild_agent = "serviceAccount:service-${data.google_project.this.number}@gcp-sa-cloudbuild.iam.gserviceaccount.com"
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

# The Cloud Build service agent (auto-created with the API) must read the PAT to drive the connection.
resource "google_secret_manager_secret_iam_member" "cloudbuild_pat_accessor" {
  count     = local.enable_cloudbuild ? 1 : 0
  secret_id = google_secret_manager_secret.github_pat[0].id
  role      = "roles/secretmanager.secretAccessor"
  member    = local.cloudbuild_agent
}

# A per-secret grant to a Google service agent can take a minute-plus to propagate, and the v2
# connection validates access synchronously with only 3 retries — so create it after the grant settles.
resource "time_sleep" "wait_for_pat_iam" {
  count           = local.enable_cloudbuild ? 1 : 0
  depends_on      = [google_secret_manager_secret_iam_member.cloudbuild_pat_accessor]
  create_duration = "90s"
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

  depends_on = [time_sleep.wait_for_pat_iam]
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

# Same, for the UI service's runtime SA — the deploy step rolls a revision that runs as it.
resource "google_service_account_iam_member" "cloudbuild_actas_ui_runtime" {
  count              = local.enable_cloudbuild ? 1 : 0
  service_account_id = google_service_account.ui_runtime[0].name
  role               = "roles/iam.serviceAccountUser"
  member             = "serviceAccount:${google_service_account.cloudbuild[0].email}"
}

# The trigger runs builds *as* the build SA, so the Cloud Build service agent must act as it.
resource "google_service_account_iam_member" "cloudbuild_agent_actas_build_sa" {
  count              = local.enable_cloudbuild ? 1 : 0
  service_account_id = google_service_account.cloudbuild[0].name
  role               = "roles/iam.serviceAccountUser"
  member             = local.cloudbuild_agent
}

# ---- Trigger: manual (API-invoked) build + deploy --------------------------------------------------

# NOT a push trigger. A push to `main` no longer auto-deploys; instead GitHub Actions runs the Gradle
# tests first and only then invokes this trigger (`gcloud builds triggers run lolae-deploy-main
# --sha=<commit>`) — so deploy is gated on green tests. `source_to_build` + `git_file_source` (with no
# `repository_event_config`) is what makes it a manual trigger over the 2nd-gen connection.
resource "google_cloudbuild_trigger" "deploy_main" {
  count           = local.enable_cloudbuild ? 1 : 0
  location        = var.region
  name            = "lolae-deploy-main"
  description     = "Build the api image and roll it out to Cloud Run. Invoked by GitHub Actions CI after tests pass."
  service_account = google_service_account.cloudbuild[0].id

  source_to_build {
    repository = google_cloudbuildv2_repository.lolae[0].id
    ref        = "refs/heads/main"
    repo_type  = "GITHUB"
  }

  git_file_source {
    path       = "cloudbuild.yaml"
    repository = google_cloudbuildv2_repository.lolae[0].id
    revision   = "refs/heads/main"
    repo_type  = "GITHUB"
  }

  depends_on = [
    google_project_iam_member.cloudbuild_log_writer,
    google_service_account_iam_member.cloudbuild_agent_actas_build_sa,
  ]
}

# ---- Workload Identity Federation: GitHub Actions invokes the deploy trigger, keyless ---------------

# GitHub Actions authenticates to GCP by exchanging its OIDC token for short-lived credentials on the
# `lolae-gha-deployer` SA — no long-lived key is stored in GitHub. The pool provider trusts only tokens
# minted by GitHub's OIDC issuer, and the attribute condition narrows that to this one repository.
# NOTE: the pool id is `-cd` (not plain `github-actions`) because a soft-deleted `github-actions` pool
# from an earlier apply reserves that id for ~30 days; a fresh id avoids the 409 without an import.
resource "google_iam_workload_identity_pool" "github" {
  count                     = local.enable_cloudbuild ? 1 : 0
  workload_identity_pool_id = "github-actions-cd"
  display_name              = "GitHub Actions"
  description               = "Keyless OIDC federation for GitHub Actions CD."
}

resource "google_iam_workload_identity_pool_provider" "github" {
  count                              = local.enable_cloudbuild ? 1 : 0
  workload_identity_pool_id          = google_iam_workload_identity_pool.github[0].workload_identity_pool_id
  workload_identity_pool_provider_id = "github"
  display_name                       = "GitHub OIDC"

  attribute_mapping = {
    "google.subject"       = "assertion.sub"
    "attribute.repository" = "assertion.repository"
  }

  # Only tokens issued for our repo may authenticate through this provider (defence in depth alongside
  # the per-repo binding on the SA below).
  attribute_condition = "assertion.repository == \"${var.github_repository}\""

  oidc {
    issuer_uri = "https://token.actions.githubusercontent.com"
  }
}

# The identity Actions impersonates. It can start builds and act as the build SA — nothing else.
resource "google_service_account" "gha_deployer" {
  count        = local.enable_cloudbuild ? 1 : 0
  account_id   = "lolae-gha-deployer"
  display_name = "Lolae GitHub Actions deploy trigger"
}

# Let Actions runs from our repo impersonate the deployer SA via the WIF pool.
resource "google_service_account_iam_member" "gha_deployer_wif" {
  count              = local.enable_cloudbuild ? 1 : 0
  service_account_id = google_service_account.gha_deployer[0].name
  role               = "roles/iam.workloadIdentityUser"
  member             = "principalSet://iam.googleapis.com/${google_iam_workload_identity_pool.github[0].name}/attribute.repository/${var.github_repository}"
}

# Start builds (run the trigger).
resource "google_project_iam_member" "gha_deployer_builds_editor" {
  count   = local.enable_cloudbuild ? 1 : 0
  project = var.project_id
  role    = "roles/cloudbuild.builds.editor"
  member  = "serviceAccount:${google_service_account.gha_deployer[0].email}"
}

# Running a trigger that is configured to run *as* the build SA requires actAs on that SA.
resource "google_service_account_iam_member" "gha_deployer_actas_build_sa" {
  count              = local.enable_cloudbuild ? 1 : 0
  service_account_id = google_service_account.cloudbuild[0].name
  role               = "roles/iam.serviceAccountUser"
  member             = "serviceAccount:${google_service_account.gha_deployer[0].email}"
}
