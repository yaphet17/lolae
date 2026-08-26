# Raw transcripts bucket — one per environment (D10). Created in every environment, including local.
resource "google_storage_bucket" "transcripts" {
  name                        = local.bucket_name
  location                    = var.region
  uniform_bucket_level_access = true
  force_destroy               = false

  versioning {
    enabled = true
  }

  lifecycle_rule {
    condition {
      age = 365
    }
    action {
      type = "Delete"
    }
  }

  depends_on = [google_project_service.services]
}
