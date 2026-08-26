# Workload Identity Federation so GitHub Actions can push images to Artifact Registry without a
# long-lived service-account key. The provider trusts only this repo; the deployer SA can do nothing
# but write images.
resource "google_iam_workload_identity_pool" "github" {
  count                     = var.provision_compute ? 1 : 0
  workload_identity_pool_id = "github-actions"
  display_name              = "GitHub Actions"
  depends_on                = [google_project_service.services]
}

resource "google_iam_workload_identity_pool_provider" "github" {
  count                              = var.provision_compute ? 1 : 0
  workload_identity_pool_id          = google_iam_workload_identity_pool.github[0].workload_identity_pool_id
  workload_identity_pool_provider_id = "github"
  display_name                       = "GitHub"

  attribute_mapping = {
    "google.subject"       = "assertion.sub"
    "attribute.repository" = "assertion.repository"
  }
  # Only tokens from this repository may exchange for a GCP credential.
  attribute_condition = "assertion.repository == \"${var.github_repository}\""

  oidc {
    issuer_uri = "https://token.actions.githubusercontent.com"
  }
}

resource "google_service_account" "deployer" {
  count        = var.provision_compute ? 1 : 0
  account_id   = "lolae-deployer"
  display_name = "Lolae CI image deployer"
}

# The deployer may push/pull images and roll new Cloud Run revisions — nothing else.
resource "google_project_iam_member" "deployer_ar_writer" {
  count   = var.provision_compute ? 1 : 0
  project = var.project_id
  role    = "roles/artifactregistry.writer"
  member  = "serviceAccount:${google_service_account.deployer[0].email}"
}

# Deploy new revisions of the Cloud Run service (image swaps in CI).
resource "google_project_iam_member" "deployer_run_developer" {
  count   = var.provision_compute ? 1 : 0
  project = var.project_id
  role    = "roles/run.developer"
  member  = "serviceAccount:${google_service_account.deployer[0].email}"
}

# A revision runs as the runtime SA, so the deployer must be allowed to act as it.
resource "google_service_account_iam_member" "deployer_actas_runtime" {
  count              = var.provision_compute ? 1 : 0
  service_account_id = google_service_account.runtime[0].name
  role               = "roles/iam.serviceAccountUser"
  member             = "serviceAccount:${google_service_account.deployer[0].email}"
}

# GitHub Actions running in this repo may impersonate the deployer SA.
resource "google_service_account_iam_member" "deployer_wif" {
  count              = var.provision_compute ? 1 : 0
  service_account_id = google_service_account.deployer[0].name
  role               = "roles/iam.workloadIdentityUser"
  member             = "principalSet://iam.googleapis.com/${google_iam_workload_identity_pool.github[0].name}/attribute.repository/${var.github_repository}"
}
