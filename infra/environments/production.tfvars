environment       = "production"
provision_compute = true
project_id        = "lolae-506710"
region            = "us-central1"

# After connecting Google Meet, the OAuth callback (on the API) bounces the user back to the UI.
meet_post_connect_redirect = "https://lolae.yafetberhanu.com/settings"

# Pin CORS to the UI origin in production (NFR-5) — no credentialed cross-origin calls from other sites.
cors_allowed_origins = "https://lolae.yafetberhanu.com"

# container_image is set by the deploy pipeline to the freshly-pushed Artifact Registry image, e.g.
#   -var="container_image=us-central1-docker.pkg.dev/lolae-506710/lolae/api:<sha>"
# db_password and webhook_token are supplied out-of-band (a secret.auto.tfvars or -var), never here.
