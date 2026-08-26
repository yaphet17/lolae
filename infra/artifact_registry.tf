# Docker repository the Cloud Run image is pushed to. The deploy workflow tags images as
# <region>-docker.pkg.dev/<project>/lolae/api:<sha>.
resource "google_artifact_registry_repository" "lolae" {
  count         = var.provision_compute ? 1 : 0
  location      = var.region
  repository_id = "lolae"
  format        = "DOCKER"
  description   = "Lolae container images"

  depends_on = [google_project_service.services]
}
