# Google Identity Platform (D8). Enables the Identity Toolkit config so the Firebase Admin SDK can
# verify ID tokens issued for this project. Email/password sign-in is enabled for the MVP.
resource "google_identity_platform_config" "default" {
  provider = google-beta
  count    = var.provision_compute ? 1 : 0
  project  = var.project_id

  sign_in {
    allow_duplicate_emails = false

    email {
      enabled           = true
      password_required = true
    }
  }

  depends_on = [google_project_service.services]
}
