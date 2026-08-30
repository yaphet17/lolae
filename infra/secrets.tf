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

# Google Meet OAuth (Phase 6, SaaS): the client secret and the refresh-token encryption key. Containers
# always exist in production; versions are written only when supplied, so Meet turns on without a code change.
resource "google_secret_manager_secret" "meet_oauth_client_secret" {
  count     = var.provision_compute ? 1 : 0
  secret_id = "lolae-meet-oauth-client-secret"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "meet_oauth_client_secret" {
  count       = var.provision_compute && var.google_client_secret != "" ? 1 : 0
  secret      = google_secret_manager_secret.meet_oauth_client_secret[0].id
  secret_data = var.google_client_secret
}

resource "google_secret_manager_secret" "meet_token_key" {
  count     = var.provision_compute ? 1 : 0
  secret_id = "lolae-meet-token-key"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "meet_token_key" {
  count       = var.provision_compute && var.meet_token_key != "" ? 1 : 0
  secret      = google_secret_manager_secret.meet_token_key[0].id
  secret_data = var.meet_token_key
}

# Multi-tenant integrations (Phase 8): AES key encrypting the Slack bot tokens and Jira API tokens each
# tenant connects. Container always exists; the version is written only when the key is supplied, so the
# tenant-resolving Jira/Slack adapters turn on without a code change.
resource "google_secret_manager_secret" "token_encryption_key" {
  count     = var.provision_compute ? 1 : 0
  secret_id = "lolae-token-encryption-key"

  replication {
    auto {}
  }

  depends_on = [google_project_service.services]
}

resource "google_secret_manager_secret_version" "token_encryption_key" {
  count       = var.provision_compute && var.token_encryption_key != "" ? 1 : 0
  secret      = google_secret_manager_secret.token_encryption_key[0].id
  secret_data = var.token_encryption_key
}
