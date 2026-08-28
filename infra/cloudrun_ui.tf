# The Nuxt UI on its own Cloud Run service, deployed the same way as the api (image built/pushed and
# rolled out by Cloud Build; Cloud Run owns nothing but the placeholder until the first deploy, so
# `image` is ignored after create). It talks to the api only over HTTP, so its runtime SA has no
# project roles, and it scales to zero (no background work, unlike the api).

# Firebase/Identity Platform web config is public (not secret) but supplied out-of-band so it stays out
# of source; auth_domain defaults to the project's firebaseapp.com domain when not overridden.
locals {
  ui_service_name      = "lolae-ui"
  firebase_auth_domain = var.firebase_auth_domain != "" ? var.firebase_auth_domain : "${var.project_id}.firebaseapp.com"
}

resource "google_service_account" "ui_runtime" {
  count        = var.provision_compute ? 1 : 0
  account_id   = "lolae-ui"
  display_name = "Lolae UI runtime"
}

resource "google_cloud_run_v2_service" "ui" {
  count               = var.provision_compute ? 1 : 0
  name                = local.ui_service_name
  location            = var.region
  deletion_protection = false
  ingress             = "INGRESS_TRAFFIC_ALL"

  template {
    service_account = google_service_account.ui_runtime[0].email

    scaling {
      min_instance_count = 0 # read-mostly SPA server, safe to scale to zero
      max_instance_count = 2
    }

    containers {
      image = var.ui_container_image

      ports {
        container_port = 8080
      }

      resources {
        cpu_idle          = true
        startup_cpu_boost = true
        limits = {
          cpu    = "1"
          memory = "512Mi"
        }
      }

      # Public runtime config the Nitro server reads at start and embeds into the app payload.
      env {
        name  = "NUXT_PUBLIC_API_BASE_URL"
        value = google_cloud_run_v2_service.api[0].uri
      }
      env {
        name  = "NUXT_PUBLIC_FIREBASE_API_KEY"
        value = var.firebase_api_key
      }
      env {
        name  = "NUXT_PUBLIC_FIREBASE_AUTH_DOMAIN"
        value = local.firebase_auth_domain
      }
      env {
        name  = "NUXT_PUBLIC_FIREBASE_PROJECT_ID"
        value = var.project_id
      }
    }
  }

  depends_on = [google_project_service.services]

  # CI (gcloud run services update --image) owns the running image after the first create.
  lifecycle {
    ignore_changes = [template[0].containers[0].image]
  }
}

# Public site; the app enforces Identity Platform auth on its own protected routes / the api enforces it
# on protected endpoints.
resource "google_cloud_run_v2_service_iam_member" "ui_public_invoker" {
  count    = var.provision_compute ? 1 : 0
  name     = google_cloud_run_v2_service.ui[0].name
  location = google_cloud_run_v2_service.ui[0].location
  role     = "roles/run.invoker"
  member   = "allUsers"
}
