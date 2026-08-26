terraform {
  required_version = ">= 1.6.0"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 6.0"
    }
    google-beta = {
      source  = "hashicorp/google-beta"
      version = "~> 6.0"
    }
    time = {
      source  = "hashicorp/time"
      version = "~> 0.12"
    }
  }

  # Remote state lives in the transcripts project's own bucket; create it once, then
  # `terraform init -backend-config=...`. Commented until the bucket exists.
  # backend "gcs" {
  #   bucket = "lolae-506710-tfstate"
  #   prefix = "lolae"
  # }
}
