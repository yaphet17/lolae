output "transcripts_bucket" {
  description = "GCS bucket raw transcripts are stored in (D10)."
  value       = google_storage_bucket.transcripts.name
}

output "service_url" {
  description = "Public URL of the Cloud Run service."
  value       = var.provision_compute ? google_cloud_run_v2_service.api[0].uri : null
}

output "ui_service_url" {
  description = "Public URL of the UI Cloud Run service."
  value       = var.provision_compute ? google_cloud_run_v2_service.ui[0].uri : null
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
  description = "Name of the manual Cloud Build deploy trigger (invoked by GitHub Actions after tests pass)."
  value       = one(google_cloudbuild_trigger.deploy_main[*].name)
}

output "gha_workload_identity_provider" {
  description = "WIF provider resource name — set as the GCP_WORKLOAD_IDENTITY_PROVIDER repo variable in GitHub Actions."
  value       = one(google_iam_workload_identity_pool_provider.github[*].name)
}

output "gha_deployer_sa" {
  description = "Deployer SA email GitHub Actions impersonates — set as the GCP_DEPLOYER_SA repo variable."
  value       = one(google_service_account.gha_deployer[*].email)
}

output "cloudbuild_connection" {
  description = "Cloud Build 2nd-gen GitHub connection (must be authorized once in the Console)."
  value       = one(google_cloudbuildv2_connection.github[*].name)
}
