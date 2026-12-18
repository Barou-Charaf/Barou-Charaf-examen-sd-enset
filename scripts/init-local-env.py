#!/usr/bin/env python3
"""Generate local credentials and Keycloak import; preserve existing .env values."""
import json, os, secrets, subprocess, shutil
from pathlib import Path
from local_env import read_env
ROOT = Path(__file__).resolve().parents[1]
os.umask(0o077)
# Install local exclusions before generating any credentials, including in fresh clones.
git_path = subprocess.run(['git', 'rev-parse', '--git-path', 'info/exclude'],
                          cwd=ROOT, capture_output=True, text=True)
if git_path.returncode == 0:
    excludes = Path(git_path.stdout.strip())
    if not excludes.is_absolute():
        excludes = ROOT / excludes
    excludes.parent.mkdir(parents=True, exist_ok=True)
    existing = excludes.read_text() if excludes.exists() else ''
    marker = '# E-Bank local files'
    if marker not in existing:
        with excludes.open('a') as out:
            out.write('\n' + marker + '\n' + '\n'.join([
                '.env', '.env.*', '!.env-example', '*.pem', '*.key', '*.p12', '*.jks',
                '/.local-secrets/', '/.local-run/', '/.gitignore', '/.agents/', '/.codex/',
                '/rapport/', '*.tex', '*.aux', '*.log', '/DEVELOPMENT_PLAN.md', '/docs/validation.md',
                '**/target/', '**/node_modules/', '**/dist/', '**/build/', '**/.angular/',
                '**/test-results/', '**/playwright-report/', '__pycache__/', '*.pyc'
            ]) + '\n')
path = ROOT / '.env'
if not path.exists():
    shutil.copyfile(ROOT / '.env-example', path)
values = read_env(path)
old = read_env(ROOT / 'infrastructure/.env')
def ensure(key, default=None):
    if not values.get(key):
        values[key] = os.environ.get(key) or default or secrets.token_hex(24)
        with path.open('a') as out:
            out.write('\n' + key + '=' + values[key] + '\n')
for key in ['DB_PASSWORD', 'AXON_TOKEN', 'AXON_ADMIN_TOKEN', 'KAFKA_PASSWORD', 'KEYCLOAK_ADMIN_PASSWORD']:
    ensure(key, old.get(key))
for key, value in {'DEMO_CLIENT_PASSWORD':'client-demo','DEMO_CLIENT2_PASSWORD':'client2-demo','DEMO_ADVISOR_PASSWORD':'advisor-demo','KEYCLOAK_PUBLIC_URL':'http://localhost:8180'}.items():
    ensure(key, value)
path.chmod(0o600)
secret_dir = ROOT / '.local-secrets'
secret_dir.mkdir(exist_ok=True)
private = secret_dir / 'mcp-private.pem'
if not private.exists():
    subprocess.run(['openssl','genpkey','-algorithm','RSA','-pkeyopt','rsa_keygen_bits:3072','-out',str(private)],check=True,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    private.chmod(0o600)
subprocess.run(['openssl','pkey','-in',str(private),'-pubout','-out',str(secret_dir/'mcp-public.pem')],check=True,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
(secret_dir/'mcp-public.pem').chmod(0o644)
(secret_dir/'axon-admin.token').write_text(values['AXON_ADMIN_TOKEN'])
# Read-only container mounts are traversable; private files retain 0600 on the host.
secret_dir.chmod(0o755)
import_dir = ROOT / '.local-run/keycloak'
import_dir.mkdir(parents=True,exist_ok=True)
mapper = {'name':'banking-audience','protocol':'openid-connect','protocolMapper':'oidc-audience-mapper','config':{'included.custom.audience':'banking-api','access.token.claim':'true','id.token.claim':'false'}}
realm = {'realm':'ebank','enabled':True,'sslRequired':'none','registrationAllowed':False,'bruteForceProtected':True,'accessTokenLifespan':300,'roles':{'realm':[{'name':'CLIENT'},{'name':'ADVISOR'}]},'clients':[
 {'clientId':'ebank-web','publicClient':True,'standardFlowEnabled':True,'directAccessGrantsEnabled':False,'redirectUris':['http://localhost:4200/*','http://127.0.0.1:4200/*','http://localhost:18080/*','http://127.0.0.1:18080/*',*[f'http://localhost:{port}/*' for port in [8081,8082,8083,8084,8085]]],'webOrigins':['http://localhost:4200','http://127.0.0.1:4200','http://localhost:18080','http://127.0.0.1:18080',*[f'http://localhost:{port}' for port in [8081,8082,8083,8084,8085]]],'attributes':{'pkce.code.challenge.method':'S256','post.logout.redirect.uris':'+'},'protocolMappers':[mapper]},
 {'clientId':'ebank-demo-cli','publicClient':True,'standardFlowEnabled':False,'directAccessGrantsEnabled':True,'protocolMappers':[mapper]}], 'users':[]}
for username, role, password, first in [('client1','CLIENT','DEMO_CLIENT_PASSWORD','Amine'),('client2','CLIENT','DEMO_CLIENT2_PASSWORD','Sara'),('advisor','ADVISOR','DEMO_ADVISOR_PASSWORD','Nadia')]:
    realm['users'].append({'username':username,'enabled':True,'emailVerified':True,'email':username+'@ebank.local','firstName':first,'lastName':'Demo','realmRoles':[role],'credentials':[{'type':'password','value':values[password],'temporary':False}]})
(import_dir/'ebank-realm.json').write_text(json.dumps(realm,indent=2))
# Keycloak runs as UID 1000; import includes demo credentials only and is ignored by Git.
import_dir.chmod(0o755)
(import_dir/'ebank-realm.json').chmod(0o644)
print('Configuration locale prête (.env préservé, clés MCP et import Keycloak générés).')
