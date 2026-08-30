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

variable "ui_container_image" {
  description = <<-EOT
    Container image for the UI Cloud Run service. Defaults to Cloud Run's public "hello" placeholder so
    `terraform apply` can create the service before the first image exists; Cloud Build then owns the
    running image (Cloud Run has `ignore_changes = [image]`).
  EOT
  type        = string
  default     = "us-docker.pkg.dev/cloudrun/container/hello"
}

# Firebase / Identity Platform web config for the UI (public, not secret). Supplied out-of-band so it
# stays out of source; auth_domain defaults to <project>.firebaseapp.com when left empty.
variable "firebase_api_key" {
  description = "Firebase Web API key for the UI (Identity Platform → Application setup details)."
  type        = string
  default     = ""
}

variable "firebase_auth_domain" {
  description = "Firebase auth domain for the UI; empty uses <project_id>.firebaseapp.com."
  type        = string
  default     = ""
}

variable "db_tier" {
  description = "Cloud SQL machine tier."
  type        = string
  default     = "db-custom-1-3840"
}

variable "prep_schedule" {
  description = "Cron schedule for the daily Prep agent tick (FR-6.1). Defaults to 08:00 daily."
  type        = string
  default     = "0 8 * * *"
}

variable "prep_time_zone" {
  description = "IANA time zone the prep_schedule is interpreted in."
  type        = string
  default     = "Etc/UTC"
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
  description = "owner/name of the GitHub repo the Cloud Build trigger watches for pushes to main."
  type        = string
  default     = "yaphet17/lolae"
}

# Jira / Slack action integrations (Phase 3, FR-5). Secrets are supplied out-of-band; the non-secret
# fields configure the adapters. Live actions turn on only when the token(s) are provided — otherwise
# the service keeps the log providers and stays deployable.
variable "jira_token" {
  description = "Jira Cloud API token for the TicketTracker adapter. Supplied out-of-band, never committed."
  type        = string
  default     = ""
  sensitive   = true
}

variable "jira_base_url" {
  description = "Jira Cloud site base URL, e.g. https://your-site.atlassian.net."
  type        = string
  default     = ""
}

variable "jira_email" {
  description = "Atlassian account email paired with the Jira API token for Basic auth."
  type        = string
  default     = ""
}

variable "jira_project_key" {
  description = "Jira project key the Backlog agent files issues into (e.g. LOL)."
  type        = string
  default     = ""
}

variable "jira_issue_type" {
  description = "Default Jira issue type for created tickets."
  type        = string
  default     = "Task"
}

variable "slack_token" {
  description = "Slack bot token for the TeamMessenger adapter. Supplied out-of-band, never committed."
  type        = string
  default     = ""
  sensitive   = true
}

variable "slack_channel" {
  description = "Channel the per-run briefing is posted to (Slack channel id or #name)."
  type        = string
  default     = "#lolae-briefings"
}

# Google Meet SaaS (per-user OAuth, Phase 6). The client id/redirect are non-secret config; the client
# secret and the refresh-token encryption key go to Secret Manager. Meet turns on only when all four are
# supplied — otherwise the service keeps provider=noop and stays deployable.
variable "google_client_id" {
  description = "OAuth 2.0 Web client id for the Meet connection consent flow."
  type        = string
  default     = ""
}

variable "google_client_secret" {
  description = "OAuth 2.0 client secret. Supplied out-of-band, stored in Secret Manager, never committed."
  type        = string
  default     = ""
  sensitive   = true
}

variable "meet_token_key" {
  description = "Base64 32-byte AES key encrypting stored Meet refresh tokens. Out-of-band, Secret Manager."
  type        = string
  default     = ""
  sensitive   = true
}

variable "token_encryption_key" {
  description = "Base64 32-byte AES key encrypting the Slack/Jira credentials tenants connect (Phase 8, multi-tenant). Setting it activates the tenant-resolving Jira/Slack adapters. Out-of-band, Secret Manager."
  type        = string
  default     = ""
  sensitive   = true
}

variable "meet_redirect_uri" {
  description = "OAuth redirect URI, e.g. https://<api-host>/v1/integrations/meet/callback."
  type        = string
  default     = ""
}

variable "meet_target_resource" {
  description = "Workspace Events target resource for a user's Meet transcripts (confirm format in docs)."
  type        = string
  default     = ""
}

variable "meet_post_connect_redirect" {
  description = "Where the OAuth callback bounces the user back to after connecting, e.g. https://<ui-host>/settings."
  type        = string
  default     = "/settings"
}

variable "meet_events_publisher_sa" {
  description = "Google-managed Workspace Events service account granted publish on the meet.events topic."
  type        = string
  default     = ""
}

variable "cors_allowed_origins" {
  description = "Comma-separated browser origins allowed to call the API (NFR-5). '*' allows any origin; production pins the UI origin."
  type        = string
  default     = "*"
}

variable "github_pat" {
  description = <<-EOT
    GitHub personal access token (classic, `repo` scope) for the Cloud Build 2nd-gen connection.
    Supplied out-of-band for a production apply and stored in Secret Manager, never committed. Empty
    (the default) disables the whole Cloud Build CD block so plans stay clean before bootstrap.
  EOT
  type        = string
  default     = ""
  sensitive   = true
}

variable "github_app_installation_id" {
  description = <<-EOT
    Installation id of the Cloud Build GitHub App on the repo (Console → Cloud Build → repositories, or
    the GitHub app-installation URL). Supplied out-of-band for a production apply; 0 (the default)
    disables the Cloud Build CD block.
  EOT
  type        = number
  default     = 0
}

locals {
  bucket_name  = "${var.project_id}-transcripts-${var.environment}"
  service_name = "lolae-api"
}
