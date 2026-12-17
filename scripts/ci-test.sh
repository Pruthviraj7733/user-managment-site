#!/usr/bin/env bash
# Run in a unique, disposable Compose project. Never reuse a developer's volumes.
set -euo pipefail
cd "$(dirname "$0")/.."
export COMPOSE_PROJECT_NAME="nexora-ci-$(openssl rand -hex 8)"
export APP_IMAGE="${1:?Pass an already built image tag}"
export POSTGRES_PASSWORD="$(openssl rand -hex 24)"
export DB_PASSWORD="$(openssl rand -hex 24)"
export ADMIN_EMAIL=admin@example.com
export ADMIN_PASSWORD="$(openssl rand -hex 24)"
export HTTP_PORT=0
chmod a+r database/init.sql
cleanup() {
  if [[ "$?" -ne 0 ]]; then
    docker compose ps -a
    docker compose logs --no-color --tail=80 web migrate
  fi
  docker compose down -v --remove-orphans
}
trap cleanup EXIT
docker compose config --quiet
docker compose up -d --wait --wait-timeout 240 --no-build
export BASE_URL="http://$(docker compose port web 8080)"
bash scripts/smoke-test.sh "$BASE_URL"
bash scripts/integration-test.sh
python3 scripts/hrms-test.py
