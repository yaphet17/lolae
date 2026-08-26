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

output "wif_provider" {
  description = "Full resource name for the Actions auth step's workload_identity_provider (repo var GCP_WORKLOAD_IDENTITY_PROVIDER)."
  value       = var.provision_compute ? google_iam_workload_identity_pool_provider.github[0].name : null
}

output "deployer_sa" {
  description = "Deployer service-account email for the Actions auth step (repo var GCP_DEPLOY_SA)."
  value       = var.provision_compute ? google_service_account.deployer[0].email : null
}
