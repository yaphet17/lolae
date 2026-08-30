# Live Jira/Slack actions turn on only when their token(s) are supplied; otherwise the service keeps
# the log providers so production stays deployable before the integrations are configured (FR-5).
locals {
  enable_jira  = var.provision_compute && var.jira_token != "" && var.jira_base_url != "" && var.jira_email != "" && var.jira_project_key != ""
  enable_slack = var.provision_compute && var.slack_token != ""
  enable_meet  = var.provision_compute && var.google_client_id != "" && var.google_client_secret != "" && var.meet_token_key != "" && var.meet_redirect_uri != ""
}

# Single Cloud Run service — serves HTTP and streams the Pub/Sub subscription (D2). The webhook is
# public at the Cloud Run layer; the app enforces the machine bearer token itself (FR-1.4).
resource "google_cloud_run_v2_service" "api" {
  count               = var.provision_compute ? 1 : 0
  name                = local.service_name
  location            = var.region
  deletion_protection = false
  ingress             = "INGRESS_TRAFFIC_ALL"

  template {
    service_account = google_service_account.runtime[0].email

    scaling {
      min_instance_count = 1 # keep one warm so the streaming-pull subscriber stays connected
      max_instance_count = 4
    }

    containers {
      image = var.container_image

      ports {
        container_port = 8080
      }

      # CPU always allocated (not just during requests): the single service also runs the Pub/Sub
      # streaming-pull subscriber and publisher on background threads (D2). Without this, Cloud Run
      # throttles CPU between requests and those threads die (dropped subscription, publisher
      # RejectedExecutionException).
      resources {
        cpu_idle          = false
        startup_cpu_boost = true
        limits = {
          cpu    = "1"
          memory = "1Gi"
        }
      }

      env {
        name  = "GCP_PROJECT_ID"
        value = var.project_id
      }
      # Structured per-run JSON logs to Cloud Logging (NFR-4) — production only; local/tests keep the
      # human-readable console pattern (this env var is unset there).
      env {
        name  = "LOGGING_STRUCTURED_FORMAT_CONSOLE"
        value = "io.lolae.api.common.observability.GoogleCloudLoggingFormatter"
      }
      env {
        name  = "LOLAE_AUTH_ENABLED"
        value = "true"
      }
      env {
        name  = "LOLAE_CORS_ALLOWED_ORIGINS"
        value = var.cors_allowed_origins
      }
      env {
        name  = "LOLAE_TRANSCRIPT_BUCKET"
        value = google_storage_bucket.transcripts.name
      }
      env {
        name  = "LOLAE_TRANSCRIPTS_TOPIC"
        value = google_pubsub_topic.transcripts_received[0].name
      }
      env {
        name  = "LOLAE_RUN_SUBSCRIPTION"
        value = google_pubsub_subscription.transcripts_received_sub[0].name
      }
      env {
        name  = "LOLAE_PREP_TOPIC"
        value = google_pubsub_topic.prep_tick[0].name
      }
      env {
        name  = "LOLAE_PREP_SUBSCRIPTION"
        value = google_pubsub_subscription.prep_tick_sub[0].name
      }
      env {
        name  = "LOLAE_PUBSUB_AUTO_PROVISION"
        value = "false"
      }
      # Adapter selection. Jira/Slack switch to their live adapters only when their tokens are set
      # (local.enable_*), otherwise the log providers keep the service deployable (FR-5.3, DC-3).
      env {
        name  = "LOLAE_TICKETS_PROVIDER"
        value = local.enable_jira ? "jira" : "log"
      }
      env {
        name  = "LOLAE_MESSENGER_PROVIDER"
        value = local.enable_slack ? "slack" : "log"
      }
      env {
        name  = "LOLAE_AI_PROVIDER"
        value = "vertex"
      }
      env {
        name  = "LOLAE_MEET_PROVIDER"
        value = local.enable_meet ? "meet" : "noop"
      }
      # Non-secret Meet config (read by the OAuth/adapters only when provider=meet).
      env {
        name  = "LOLAE_MEET_OAUTH_CLIENT_ID"
        value = var.google_client_id
      }
      env {
        name  = "LOLAE_MEET_REDIRECT_URI"
        value = var.meet_redirect_uri
      }
      env {
        name  = "LOLAE_MEET_TARGET_RESOURCE"
        value = var.meet_target_resource
      }
      env {
        name  = "LOLAE_MEET_POST_CONNECT_REDIRECT"
        value = var.meet_post_connect_redirect
      }
      env {
        name  = "LOLAE_MEET_NOTIFICATION_TOPIC"
        value = var.provision_compute ? google_pubsub_topic.meet_events[0].id : ""
      }
      env {
        name  = "LOLAE_MEET_EVENTS_SUBSCRIPTION"
        value = "meet.events.sub"
      }
      dynamic "env" {
        for_each = local.enable_meet ? [1] : []
        content {
          name = "LOLAE_MEET_OAUTH_CLIENT_SECRET"
          value_source {
            secret_key_ref {
              secret  = google_secret_manager_secret.meet_oauth_client_secret[0].secret_id
              version = "latest"
            }
          }
        }
      }
      dynamic "env" {
        for_each = local.enable_meet ? [1] : []
        content {
          name = "LOLAE_MEET_TOKEN_KEY"
          value_source {
            secret_key_ref {
              secret  = google_secret_manager_secret.meet_token_key[0].secret_id
              version = "latest"
            }
          }
        }
      }
      # Non-secret Jira/Slack config (read by the adapters only when their provider is active).
      env {
        name  = "LOLAE_JIRA_BASE_URL"
        value = var.jira_base_url
      }
      env {
        name  = "LOLAE_JIRA_EMAIL"
        value = var.jira_email
      }
      env {
        name  = "LOLAE_JIRA_PROJECT_KEY"
        value = var.jira_project_key
      }
      env {
        name  = "LOLAE_JIRA_ISSUE_TYPE"
        value = var.jira_issue_type
      }
      env {
        name  = "LOLAE_SLACK_CHANNEL"
        value = var.slack_channel
      }
      env {
        name  = "LOLAE_BRIEFING_CHANNEL"
        value = var.slack_channel
      }
      dynamic "env" {
        for_each = local.enable_jira ? [1] : []
        content {
          name = "LOLAE_JIRA_API_TOKEN"
          value_source {
            secret_key_ref {
              secret  = google_secret_manager_secret.jira_token[0].secret_id
              version = "latest"
            }
          }
        }
      }
      dynamic "env" {
        for_each = local.enable_slack ? [1] : []
        content {
          name = "LOLAE_SLACK_TOKEN"
          value_source {
            secret_key_ref {
              secret  = google_secret_manager_secret.slack_token[0].secret_id
              version = "latest"
            }
          }
        }
      }
      env {
        name  = "SPRING_DATASOURCE_URL"
        value = "jdbc:postgresql:///lolae?cloudSqlInstance=${google_sql_database_instance.postgres[0].connection_name}&socketFactory=com.google.cloud.sql.postgres.SocketFactory"
      }
      env {
        name  = "SPRING_DATASOURCE_USERNAME"
        value = google_sql_user.app[0].name
      }
      env {
        name = "SPRING_DATASOURCE_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = google_secret_manager_secret.db_password[0].secret_id
            version = "latest"
          }
        }
      }
      env {
        name = "LOLAE_WEBHOOK_TOKEN"
        value_source {
          secret_key_ref {
            secret  = google_secret_manager_secret.webhook_token[0].secret_id
            version = "latest"
          }
        }
      }
    }
  }

  depends_on = [
    google_project_service.services,
    google_secret_manager_secret_version.db_password,
    google_secret_manager_secret_version.webhook_token,
    google_secret_manager_secret_version.jira_token,
    google_secret_manager_secret_version.slack_token,
    google_secret_manager_secret_version.meet_oauth_client_secret,
    google_secret_manager_secret_version.meet_token_key,
  ]

  # CI (gcloud run services update --image) owns the running image; Terraform sets it only on first
  # create and ignores it thereafter so a later local apply doesn't revert a CI-deployed revision.
  lifecycle {
    ignore_changes = [template[0].containers[0].image]
  }
}

# Public invocation; app-level auth guards the endpoints.
resource "google_cloud_run_v2_service_iam_member" "public_invoker" {
  count    = var.provision_compute ? 1 : 0
  name     = google_cloud_run_v2_service.api[0].name
  location = google_cloud_run_v2_service.api[0].location
  role     = "roles/run.invoker"
  member   = "allUsers"
}
