variable "project_id" {
  description = "GCP project id."
  type        = string
  default     = "lolae-506710"
}

variable "region" {
  description = "Default region for regional resources (Cloud Run, Cloud SQL)."
  type        = string
  default     = "us-central1"
}

variable "environment" {
  description = "Deployment environment. One of: local, production (D7)."
  type        = string
  validation {
    condition     = contains(["local", "production"], var.environment)
    error_message = "environment must be 'local' or 'production'."
  }
}

variable "provision_compute" {
  description = <<-EOT
    When true, provision the cloud runtime (Cloud Run, Cloud SQL, Pub/Sub subscription,
    Cloud Scheduler, Identity Platform, secrets). Local sets this false — local runs on
    Docker Compose and only needs its GCS bucket (D10).
  EOT
  type        = bool
  default     = true
}

variable "container_image" {
  description = "Fully-qualified container image for the Cloud Run service (Artifact Registry)."
  type        = string
  default     = ""
}

variable "db_tier" {
  description = "Cloud SQL machine tier."
  type        = string
  default     = "db-custom-1-3840"
}

variable "db_password" {
  description = "Password for the Cloud SQL application user. Provide via a secret tfvars, never committed."
  type        = string
  default     = ""
  sensitive   = true
}

variable "webhook_token" {
  description = "Machine bearer token for the transcript webhook (FR-1.4). Supplied out-of-band."
  type        = string
  default     = ""
  sensitive   = true
}

variable "github_repository" {
  description = "owner/name of the GitHub repo allowed to push images via Workload Identity Federation."
  type        = string
  default     = "yaphet17/lolae"
}

locals {
  bucket_name  = "${var.project_id}-transcripts-${var.environment}"
  service_name = "lolae-api"
}
