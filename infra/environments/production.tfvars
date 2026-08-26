environment       = "production"
provision_compute = true
project_id        = "lolae-506710"
region            = "us-central1"

# container_image is set by the deploy pipeline to the freshly-pushed Artifact Registry image, e.g.
#   -var="container_image=us-central1-docker.pkg.dev/lolae-506710/lolae/api:<sha>"
# db_password and webhook_token are supplied out-of-band (a secret.auto.tfvars or -var), never here.
