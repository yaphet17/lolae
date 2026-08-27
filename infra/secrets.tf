# Secret Manager containers. Values are provided out-of-band (or via a secret tfvars) so nothing
# sensitive is committed.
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

# Jira / Slack action tokens (Phase 3, FR-5). Container always exists in production; the version is
# written only when the token is supplied, so live actions can be turned on without a code change.
resource "google_secret_manager_secret" "jira_token" {
  count     = var.provision_compute ? 1 : 0
  secret_id = "lolae-jira-token"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "jira_token" {
  count       = var.provision_compute && var.jira_token != "" ? 1 : 0
  secret      = google_secret_manager_secret.jira_token[0].id
  secret_data = var.jira_token
}

resource "google_secret_manager_secret" "slack_token" {
  count     = var.provision_compute ? 1 : 0
  secret_id = "lolae-slack-token"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "slack_token" {
  count       = var.provision_compute && var.slack_token != "" ? 1 : 0
  secret      = google_secret_manager_secret.slack_token[0].id
  secret_data = var.slack_token
}
