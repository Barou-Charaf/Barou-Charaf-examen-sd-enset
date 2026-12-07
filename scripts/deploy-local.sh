#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ $# -gt 1 || ( $# -eq 1 && "$1" != "--no-build" ) ]]; then
  echo 'Usage: scripts/deploy-local.sh [--no-build]' >&2
  exit 2
fi
# Création exclusive : ne jamais remplacer un mot de passe déjà utilisé.
python3 - <<'PY'
from pathlib import Path
import os, secrets
path = Path('infrastructure/.env')
if not path.exists():
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, 'w') as stream:
        stream.write('DB_PASSWORD=' + secrets.token_hex(24) + '\n')
PY
compose=(docker compose --env-file infrastructure/.env -f compose.yml)
"${compose[@]}" config --quiet
if [[ "${1:-}" != "--no-build" ]]; then
  mvn -B -DskipTests package
  npm --prefix frontend ci
  npm --prefix frontend run build
  "${compose[@]}" build
fi
"${compose[@]}" up -d --no-build --wait --wait-timeout 900
python3 scripts/check-compose.py --url "http://127.0.0.1:${WEB_PORT:-18080}"
