#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

SERVER_PORT="${SERVER_PORT:-8080}"
BASE_URL="http://localhost:${SERVER_PORT}"

echo "==> 1. Starting SQL Server 2022 via Docker Compose"
docker compose up -d sqlserver
docker compose up sqlserver-init

echo "==> 2. Running Backend Unit, MockMvc & Testcontainers Integration Suite"
(cd sut-backend && ./mvnw verify)

echo "==> 3. Starting MobileBank Spring Boot SUT on port ${SERVER_PORT}"
rm -f logs/mobilebank-api.log
mkdir -p logs evidence/newman evidence/playwright evidence/logs evidence/sql

SERVER_PORT="$SERVER_PORT" LOG_FILE_PATH="$ROOT_DIR/logs/mobilebank-api.log" \
  nohup java -jar sut-backend/target/mobilebank-sut-1.0.0.jar > logs/sut-stdout.log 2>&1 &
SUT_PID=$!
trap 'kill $SUT_PID 2>/dev/null || true' EXIT

HEALTHY=false
for i in $(seq 1 30); do
  if curl -fsS "${BASE_URL}/api/v1/health" >/dev/null 2>&1; then
    echo "SUT is healthy at ${BASE_URL}."
    HEALTHY=true
    break
  fi
  sleep 1
done

if [[ "$HEALTHY" != "true" ]]; then
  echo "ERROR: MobileBank SUT failed to become healthy at ${BASE_URL} within 30s" >&2
  tail -n 40 logs/sut-stdout.log >&2 || true
  exit 1
fi

echo "==> 4. Running Postman/Newman REST & SOAP Collection"
bash api-postman/scripts/run-newman.sh api-postman/environments/local.postman_environment.json "$BASE_URL"

echo "==> 5. Running Playwright Mobile-Viewport E2E Suite"
(cd e2e-playwright && BASE_URL="$BASE_URL" npx playwright test)

echo "==> 6. Type-checking Appium + WebdriverIO Suite"
(cd mobile-appium-wdio && npm run typecheck)

echo "==> 7. Verifying SQL Server Stored Procedures & Transaction Integrity"
bash scripts/verify-sqlserver.sh

echo "==> 8. Analyzing Server Logs"
python3 logs-analysis/analyze_logs.py --input logs/mobilebank-api.log --output evidence/logs/log-analysis-report.md

echo "==> All MobileBank QA Suites completed successfully!"
