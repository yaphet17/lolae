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

# Google Workspace Events delivers Meet transcript.fileGenerated events here (FR-1.1). The Cloud Run
# service streams the pull subscription and converges each event onto the run pipeline (Phase 6).
resource "google_pubsub_topic" "meet_events" {
  count      = var.provision_compute ? 1 : 0
  name       = "meet.events"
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

# The single Cloud Run service also streams prep.tick, running the Prep agent (A6) when the daily
# Cloud Scheduler job publishes to the topic (FR-6.1).
resource "google_pubsub_subscription" "prep_tick_sub" {
  count = var.provision_compute ? 1 : 0
  name  = "prep.tick.sub"
  topic = google_pubsub_topic.prep_tick[0].id

  ack_deadline_seconds       = 60
  message_retention_duration = "604800s" # 7 days

  retry_policy {
    minimum_backoff = "10s"
    maximum_backoff = "600s"
  }
}

resource "google_pubsub_subscription" "meet_events_sub" {
  count = var.provision_compute ? 1 : 0
  name  = "meet.events.sub"
  topic = google_pubsub_topic.meet_events[0].id

  ack_deadline_seconds       = 60
  message_retention_duration = "604800s" # 7 days

  retry_policy {
    minimum_backoff = "10s"
    maximum_backoff = "600s"
  }
}
