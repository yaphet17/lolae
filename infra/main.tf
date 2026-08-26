provider "google" {
  project = var.project_id
  region  = var.region
}

provider "google-beta" {
  project = var.project_id
  region  = var.region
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
    "iam.googleapis.com",
    "iamcredentials.googleapis.com",
  ] : ["storage.googleapis.com"])

  service            = each.value
  disable_on_destroy = false
}
