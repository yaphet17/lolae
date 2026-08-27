# Runtime service account for the Cloud Run service, least-privilege for what Phase 1 uses.
resource "google_service_account" "runtime" {
  count        = var.provision_compute ? 1 : 0
  account_id   = "lolae-api"
  display_name = "Lolae API runtime"
}

locals {
  runtime_sa = var.provision_compute ? "serviceAccount:${google_service_account.runtime[0].email}" : ""
}

resource "google_project_iam_member" "cloudsql_client" {
  count   = var.provision_compute ? 1 : 0
  project = var.project_id
  role    = "roles/cloudsql.client"
  member  = local.runtime_sa
}

resource "google_project_iam_member" "pubsub_editor" {
  count   = var.provision_compute ? 1 : 0
  project = var.project_id
  role    = "roles/pubsub.editor"
  member  = local.runtime_sa
}

resource "google_project_iam_member" "firebase_auth_viewer" {
  count   = var.provision_compute ? 1 : 0
  project = var.project_id
  role    = "roles/firebaseauth.viewer"
  member  = local.runtime_sa
}

# Vertex AI (Gemini) access for the agent fleet when LOLAE_AI_PROVIDER=vertex.
resource "google_project_iam_member" "vertex_ai_user" {
  count   = var.provision_compute ? 1 : 0
  project = var.project_id
  role    = "roles/aiplatform.user"
  member  = local.runtime_sa
}

# Object-level access on just the transcripts bucket.
resource "google_storage_bucket_iam_member" "transcripts_object_admin" {
  count  = var.provision_compute ? 1 : 0
  bucket = google_storage_bucket.transcripts.name
  role   = "roles/storage.objectAdmin"
  member = local.runtime_sa
}

# Read access to just the secrets the service consumes.
resource "google_secret_manager_secret_iam_member" "webhook_token_accessor" {
  count     = var.provision_compute ? 1 : 0
  secret_id = google_secret_manager_secret.webhook_token[0].id
  role      = "roles/secretmanager.secretAccessor"
  member    = local.runtime_sa
}

resource "google_secret_manager_secret_iam_member" "db_password_accessor" {
  count     = var.provision_compute ? 1 : 0
  secret_id = google_secret_manager_secret.db_password[0].id
  role      = "roles/secretmanager.secretAccessor"
  member    = local.runtime_sa
}

resource "google_secret_manager_secret_iam_member" "jira_token_accessor" {
  count     = var.provision_compute ? 1 : 0
  secret_id = google_secret_manager_secret.jira_token[0].id
  role      = "roles/secretmanager.secretAccessor"
  member    = local.runtime_sa
}

resource "google_secret_manager_secret_iam_member" "slack_token_accessor" {
  count     = var.provision_compute ? 1 : 0
  secret_id = google_secret_manager_secret.slack_token[0].id
  role      = "roles/secretmanager.secretAccessor"
  member    = local.runtime_sa
}
