# billing_project + user_project_override route APIs that require a quota project (e.g. Identity
# Platform / identitytoolkit) through this project instead of the caller's ADC quota project.
provider "google" {
  project               = var.project_id
  region                = var.region
  billing_project       = var.project_id
  user_project_override = true
}

provider "google-beta" {
  project               = var.project_id
  region                = var.region
  billing_project       = var.project_id
  user_project_override = true
}

# APIs the stack depends on. Enabling is idempotent and safe to keep declared.
resource "google_project_service" "services" {
  for_each = toset(var.provision_compute ? [
    "run.googleapis.com",
    "sqladmin.googleapis.com",
    "pubsub.googleapis.com",
    "storage.googleapis.com",
    "secretmanager.googleapis.com",
    "identitytoolkit.googleapis.com",
    "cloudscheduler.googleapis.com",
    "artifactregistry.googleapis.com",
    "cloudbuild.googleapis.com",
    "aiplatform.googleapis.com",
    "meet.googleapis.com",            # Meet REST API (transcript/conference fetch)
    "workspaceevents.googleapis.com", # Workspace Events (Meet transcript.fileGenerated → Pub/Sub)
    "calendar-json.googleapis.com",   # Calendar API (external attendee domains for prospect resolution)
    "drive.googleapis.com",           # Drive API (download the transcript file)
    "iam.googleapis.com",
    "iamcredentials.googleapis.com", # WIF token exchange (GitHub Actions → deployer SA)
    "sts.googleapis.com",
  ] : ["storage.googleapis.com"])

  service            = each.value
  disable_on_destroy = false
}
