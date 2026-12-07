#!/usr/bin/env bash
set -euo pipefail

# Deploys DINA to Google Cloud Run connected to Cloud SQL PostgreSQL.
# Pass credentials via environment variables; never store secrets in the repo.
: "${GCP_PROJECT:?Set GCP_PROJECT}"
: "${GCP_REGION:=us-east1}"
: "${SERVICE_NAME:=dina-service}"
: "${AR_REPO:=dina}"
: "${RUNTIME_SA_NAME:=dina-run-sa}"
: "${CLOUD_SQL_CONNECTION:?Set CLOUD_SQL_CONNECTION (project:region:instance)}"
: "${DB_NAME:=dina}"
: "${DB_USER:=dina}"
: "${DB_PASS:?Set DB_PASS}"

IMAGE="${GCP_REGION}-docker.pkg.dev/${GCP_PROJECT}/${AR_REPO}/${SERVICE_NAME}:latest"
JDBC_URL="jdbc:postgresql:///${DB_NAME}?cloudSqlInstance=${CLOUD_SQL_CONNECTION}&socketFactory=com.google.cloud.sql.postgres.SocketFactory"
RUNTIME_SA="${RUNTIME_SA_NAME}@${GCP_PROJECT}.iam.gserviceaccount.com"

gcloud --quiet config set project "${GCP_PROJECT}"

if ! gcloud --quiet artifacts repositories describe "${AR_REPO}" \
  --location="${GCP_REGION}" >/dev/null 2>&1; then
  gcloud --quiet artifacts repositories create "${AR_REPO}" \
    --repository-format=docker \
    --location="${GCP_REGION}" \
    --description="DINA container images"
fi

if ! gcloud --quiet iam service-accounts describe "${RUNTIME_SA}" >/dev/null 2>&1; then
  gcloud --quiet iam service-accounts create "${RUNTIME_SA_NAME}" \
    --display-name="DINA Cloud Run Service Account"
  sleep 5
fi

for attempt in 1 2 3 4 5; do
  if gcloud --quiet projects add-iam-policy-binding "${GCP_PROJECT}" \
    --member="serviceAccount:${RUNTIME_SA}" \
    --role="roles/cloudsql.client" >/dev/null 2>&1; then
    break
  fi
  sleep 3
done
gcloud --quiet projects add-iam-policy-binding "${GCP_PROJECT}" \
  --member="serviceAccount:${RUNTIME_SA}" \
  --role="roles/cloudsql.client" >/dev/null

if command -v docker >/dev/null 2>&1; then
  gcloud --quiet auth configure-docker "${GCP_REGION}-docker.pkg.dev"
  docker build -t "${IMAGE}" .
  docker push "${IMAGE}"
else
  gcloud --quiet builds submit --tag "${IMAGE}" .
fi

gcloud --quiet run deploy "${SERVICE_NAME}" \
  --image "${IMAGE}" \
  --region "${GCP_REGION}" \
  --platform managed \
  --service-account "${RUNTIME_SA}" \
  --allow-unauthenticated \
  --add-cloudsql-instances "${CLOUD_SQL_CONNECTION}" \
  --set-env-vars "SPRING_DATASOURCE_URL=${JDBC_URL},SPRING_DATASOURCE_USERNAME=${DB_USER},SPRING_DATASOURCE_PASSWORD=${DB_PASS},DINA_UNIVERSITY_ID=columbia" \
  --memory 1Gi \
  --min-instances 0 \
  --max-instances 3
