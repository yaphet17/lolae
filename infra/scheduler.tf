# Daily prep tick (FR-6.1): Cloud Scheduler publishes to the prep.tick topic; the Cloud Run service's
# subscriber runs the Prep agent (A6) — prep briefs for prospects with expected follow-ups and any new
# cross-prospect signals. The schedule is a config knob, not code.
resource "google_cloud_scheduler_job" "prep_tick" {
  count       = var.provision_compute ? 1 : 0
  name        = "lolae-prep-tick"
  description = "Daily trigger for the Lolae Prep agent (A6)."
  schedule    = var.prep_schedule
  time_zone   = var.prep_time_zone
  region      = var.region

  pubsub_target {
    topic_name = google_pubsub_topic.prep_tick[0].id
    data       = base64encode("{\"reason\":\"scheduled\"}")
  }

  depends_on = [
    google_project_service.services,
    google_pubsub_topic_iam_member.scheduler_publisher,
  ]
}

# Cloud Scheduler publishes as its service agent; grant it publish on just the prep.tick topic.
resource "google_project_service_identity" "scheduler" {
  count    = var.provision_compute ? 1 : 0
  provider = google-beta
  project  = var.project_id
  service  = "cloudscheduler.googleapis.com"
}

resource "google_pubsub_topic_iam_member" "scheduler_publisher" {
  count  = var.provision_compute ? 1 : 0
  topic  = google_pubsub_topic.prep_tick[0].id
  role   = "roles/pubsub.publisher"
  member = "serviceAccount:${google_project_service_identity.scheduler[0].email}"
}
