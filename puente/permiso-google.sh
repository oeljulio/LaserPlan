#!/bin/bash
# Se ejecuta una sola vez en la consola de Google (Cloud Shell), por el dueño del proyecto.
# Deja que GitHub Actions de oeljulio/LaserPlan publique el puente, sin crear ninguna clave.
set -e
PROYECTO=laserplan
NUMERO=427296986117
REPO=oeljulio/LaserPlan
PUBLICA=github-puente@$PROYECTO.iam.gserviceaccount.com
EJECUTA=puente-run@$PROYECTO.iam.gserviceaccount.com

gcloud config set project $PROYECTO
gcloud services enable run.googleapis.com artifactregistry.googleapis.com \
  iam.googleapis.com iamcredentials.googleapis.com sts.googleapis.com
gcloud artifacts repositories create puente --repository-format=docker --location=us-central1
# Una cuenta publica y otra, sin ningún permiso, ejecuta el puente.
gcloud iam service-accounts create github-puente
gcloud iam service-accounts create puente-run
sleep 30
gcloud projects add-iam-policy-binding $PROYECTO \
  --member=serviceAccount:$PUBLICA --role=roles/run.admin --condition=None
gcloud artifacts repositories add-iam-policy-binding puente --location=us-central1 \
  --member=serviceAccount:$PUBLICA --role=roles/artifactregistry.writer
gcloud iam service-accounts add-iam-policy-binding $EJECUTA \
  --member=serviceAccount:$PUBLICA --role=roles/iam.serviceAccountUser
# Solo las ramas main y bim/claude-modelar de este repositorio pueden usar la cuenta.
gcloud iam workload-identity-pools create github --location=global
gcloud iam workload-identity-pools providers create-oidc laserplan --location=global \
  --workload-identity-pool=github --issuer-uri=https://token.actions.githubusercontent.com \
  --attribute-mapping=google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.ref=assertion.ref \
  --attribute-condition="assertion.repository=='$REPO' && (assertion.ref=='refs/heads/main' || assertion.ref=='refs/heads/bim/claude-modelar')"
gcloud iam service-accounts add-iam-policy-binding $PUBLICA --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$NUMERO/locations/global/workloadIdentityPools/github/attribute.repository/$REPO"
echo "LISTO"
