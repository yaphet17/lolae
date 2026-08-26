# Pipeline topics. transcripts.received drives the ingestion→run pipeline; prep.tick drives the
# scheduled Prep agent (A6, wired in Phase 4). The subscription is a pull subscription — the single
# Cloud Run service streams from it (D2).
resource "google_pubsub_topic" "transcripts_received" {
  count      = var.provision_compute ? 1 : 0
  name       = "transcripts.received"
  depends_on = [google_project_service.services]
}

resource "google_pubsub_topic" "prep_tick" {
  count      = var.provision_compute ? 1 : 0
  name       = "prep.tick"
  depends_on = [google_project_service.services]
}

resource "google_pubsub_subscription" "transcripts_received_sub" {
  count = var.provision_compute ? 1 : 0
  name  = "transcripts.received.sub"
  topic = google_pubsub_topic.transcripts_received[0].id

  ack_deadline_seconds       = 60
  message_retention_duration = "604800s" # 7 days

  retry_policy {
    minimum_backoff = "10s"
    maximum_backoff = "600s"
  }
}
