# Cloud SQL Postgres (D1). pgvector is enabled by the Flyway V1 migration (CREATE EXTENSION vector),
# which Cloud SQL for Postgres supports.
resource "google_sql_database_instance" "postgres" {
  count            = var.provision_compute ? 1 : 0
  name             = "lolae-pg"
  database_version = "POSTGRES_16"
  region           = var.region

  settings {
    edition           = "ENTERPRISE" # ENTERPRISE_PLUS rejects db-custom-* tiers; ENTERPRISE allows them
    tier              = var.db_tier
    availability_type = "ZONAL"
    disk_autoresize   = true

    backup_configuration {
      enabled = true
    }

    ip_configuration {
      # Public IP reached through the Cloud SQL connector from Cloud Run (no VPC for the MVP).
      ipv4_enabled = true
    }
  }

  deletion_protection = true
  depends_on          = [google_project_service.services]
}

resource "google_sql_database" "lolae" {
  count    = var.provision_compute ? 1 : 0
  name     = "lolae"
  instance = google_sql_database_instance.postgres[0].name
}

resource "google_sql_user" "app" {
  count    = var.provision_compute ? 1 : 0
  name     = "lolae"
  instance = google_sql_database_instance.postgres[0].name
  password = var.db_password
}
