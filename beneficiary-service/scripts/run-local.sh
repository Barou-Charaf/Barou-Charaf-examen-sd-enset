#!/usr/bin/env bash
# Aucun secret n'est écrit sur disque ou passé dans les arguments de commande.
set -euo pipefail
service_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
for tool in mvn psql python3; do
  command -v "$tool" >/dev/null || { echo "Outil requis absent : $tool" >&2; exit 1; }
done
export DB_URL="${DB_URL:-jdbc:postgresql://localhost:5432/beneficiaries}"
export DB_USERNAME="${DB_USERNAME:-beneficiaries}"
export AXON_SERVERS="${AXON_SERVERS:-localhost:8124}"
if [[ -z "${DB_PASSWORD:-}" ]]; then
  if [[ ! -t 0 ]]; then
    echo 'DB_PASSWORD absente : lance ce script dans un terminal pour saisir le mot de passe PostgreSQL.' >&2
    exit 1
  fi
  read -rs -p "Mot de passe PostgreSQL pour ${DB_USERNAME} : " DB_PASSWORD
  echo
fi
[[ -n "$DB_PASSWORD" ]] || { echo 'Le mot de passe ne peut pas être vide.' >&2; exit 1; }
export DB_PASSWORD
# Convertir seulement une URL PostgreSQL simple ; ne jamais afficher les secrets.
connection="$(python3 - <<'PY'
import os,sys
from urllib.parse import urlsplit,unquote
u=urlsplit(os.environ['DB_URL'].removeprefix('jdbc:'))
if u.scheme != 'postgresql' or not u.hostname or not u.path.strip('/') or u.username or u.password or u.query or u.fragment:
    sys.exit('DB_URL attendue : jdbc:postgresql://hote:port/base (sans identifiants ni paramètres).')
for v in [u.hostname,str(u.port or 5432),unquote(u.path[1:])]:
    if '\n' in v or '\r' in v: sys.exit('DB_URL invalide.')
    print(v)
PY
)"
mapfile -t parts <<< "$connection"
if ! PGHOST="${parts[0]}" PGPORT="${parts[1]}" PGDATABASE="${parts[2]}" PGUSER="$DB_USERNAME" PGPASSWORD="$DB_PASSWORD" PGCONNECT_TIMEOUT=5 psql -X -w -v ON_ERROR_STOP=1 -Atqc 'SELECT 1' >/dev/null; then
  echo 'Connexion PostgreSQL refusée. Vérifie la base, le rôle et son vrai mot de passe ; le mot de passe du compte Linux peut être différent.' >&2
  exit 1
fi
python3 - <<'PY'
import os,socket,sys
for endpoint in os.environ['AXON_SERVERS'].split(','):
    host,sep,port=endpoint.strip().rpartition(':')
    if not sep: host,port=endpoint.strip(),'8124'
    try:
        with socket.create_connection((host,int(port)),timeout=3): pass
        break
    except (OSError,ValueError): continue
else:
    sys.exit('Axon Server inaccessible. Démarre Axon Server puis vérifie AXON_SERVERS (port gRPC 8124).')
PY
echo 'Connexion PostgreSQL validée et port Axon accessible. Démarrage du service...'
cd "$service_dir"
exec mvn spring-boot:run "$@"
