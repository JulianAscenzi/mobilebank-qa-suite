#!/usr/bin/env bash
set -euo pipefail

ENV_FILE="${1:-api-postman/environments/local.postman_environment.json}"
BASE_URL="${2:-${BASE_URL:-}}"
mkdir -p evidence/newman

CMD=(
  newman run api-postman/collections/MobileBank_REST_SOAP.postman_collection.json
  -e "$ENV_FILE"
  --reporters cli,junit,htmlextra
  --reporter-junit-export evidence/newman/newman-results.xml
  --reporter-htmlextra-export evidence/newman/newman-report.html
)

if [[ -n "$BASE_URL" ]]; then
  CMD+=(--env-var "baseUrl=$BASE_URL")
fi

"${CMD[@]}"
