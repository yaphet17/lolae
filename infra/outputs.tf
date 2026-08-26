output "transcripts_bucket" {
  description = "GCS bucket raw transcripts are stored in (D10)."
  value       = google_storage_bucket.transcripts.name
}

output "service_url" {
  description = "Public URL of the Cloud Run service."
  value       = var.provision_compute ? google_cloud_run_v2_service.api[0].uri : null
}

output "cloudsql_connection_name" {
  description = "Cloud SQL instance connection name for the socket-factory JDBC URL."
  value       = var.provision_compute ? google_sql_database_instance.postgres[0].connection_name : null
}

output "cloudbuild_sa" {
  description = "Service account the Cloud Build CD trigger runs as."
  value       = one(google_service_account.cloudbuild[*].email)
}

output "cloudbuild_trigger" {
  description = "Name of the push-to-main Cloud Build trigger."
  value       = one(google_cloudbuild_trigger.deploy_main[*].name)
}

output "cloudbuild_connection" {
  description = "Cloud Build 2nd-gen GitHub connection (must be authorized once in the Console)."
  value       = one(google_cloudbuildv2_connection.github[*].name)
}
