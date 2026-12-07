#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
secret_file="$project_dir/infrastructure/.env"
command -v docker >/dev/null || { echo 'Docker est requis.' >&2; exit 1; }
docker compose version >/dev/null
if [[ ! -f "$secret_file" ]]; then
  (umask 077; python3 - "$secret_file" <<'PY'
import secrets,sys
with open(sys.argv[1], 'x') as f:
    f.write('DB_PASSWORD='+secrets.token_hex(24)+'\n')
PY
  )
fi
# Le fichier reste une donnée : il n'est jamais exécuté comme un script shell.
DB_PASSWORD="$(python3 - "$secret_file" <<'PY'
import sys
lines=[line.strip().split('=',1)[1] for line in open(sys.argv[1]) if line.startswith('DB_PASSWORD=')]
if len(lines)!=1 or not lines[0]: sys.exit('DB_PASSWORD absente ou ambiguë dans infrastructure/.env')
print(lines[0])
PY
)"
export DB_PASSWORD
export DB_URL=jdbc:postgresql://localhost:15432/beneficiaries
export DB_USERNAME=beneficiaries
export AXON_SERVERS=localhost:18124
docker compose --env-file "$secret_file" -f "$project_dir/infrastructure/compose.yml" up -d --wait --wait-timeout 240
if [[ "${1:-}" == '--infra-only' ]]; then exit 0; fi
exec "$project_dir/beneficiary-service/scripts/run-local.sh" "$@"
