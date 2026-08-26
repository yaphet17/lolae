# Secret Manager containers. Values are provided out-of-band (or via a secret tfvars) so nothing
# sensitive is committed. Later phases add jira-token and slack-token here.
resource "google_secret_manager_secret" "webhook_token" {
  count     = var.provision_compute ? 1 : 0
  secret_id = "lolae-webhook-token"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "webhook_token" {
  count       = var.provision_compute && var.webhook_token != "" ? 1 : 0
  secret      = google_secret_manager_secret.webhook_token[0].id
  secret_data = var.webhook_token
}

resource "google_secret_manager_secret" "db_password" {
  count     = var.provision_compute ? 1 : 0
  secret_id = "lolae-db-password"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "db_password" {
  count       = var.provision_compute && var.db_password != "" ? 1 : 0
  secret      = google_secret_manager_secret.db_password[0].id
  secret_data = var.db_password
}
