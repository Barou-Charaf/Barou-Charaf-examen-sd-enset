#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python3 scripts/init-local-env.py
export LOCAL_UID="$(id -u)" LOCAL_GID="$(id -g)"
compose=(docker compose --env-file .env -f compose.yml)
"${compose[@]}" config --quiet
if [[ "${1:-}" != "--no-build" ]]; then
  mvn -B verify
  npm --prefix angular-frontend ci
  npm --prefix angular-frontend run build
  "${compose[@]}" build
fi
"${compose[@]}" up -d --wait --wait-timeout 600 postgres transfers-postgres credits-postgres notifications-postgres chatbot-postgres keycloak-postgres kafka keycloak axonserver
python3 scripts/init-axon.py --full
python3 scripts/sync-keycloak.py
"${compose[@]}" up -d --no-build --wait --wait-timeout 900
python3 scripts/demo-scenarios.py --url "http://localhost:${WEB_PORT:-18080}"
