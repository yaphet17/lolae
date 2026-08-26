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
          memory = "512Mi"
        }
      }

      env {
        name  = "GCP_PROJECT_ID"
        value = var.project_id
      }
      env {
        name  = "LOLAE_AUTH_ENABLED"
        value = "true"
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
        name  = "LOLAE_PUBSUB_AUTO_PROVISION"
        value = "false"
      }
      # Phase 1 adapter selection — log/canned/noop until the vendor adapters land.
      env {
        name  = "LOLAE_TICKETS_PROVIDER"
        value = "log"
      }
      env {
        name  = "LOLAE_MESSENGER_PROVIDER"
        value = "log"
      }
      env {
        name  = "LOLAE_AI_PROVIDER"
        value = "canned"
      }
      env {
        name  = "LOLAE_MEET_PROVIDER"
        value = "noop"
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
