#!/usr/bin/env python3
"""Update demo OIDC client URLs on an existing realm; leave accounts and passwords intact."""
import json, urllib.request, urllib.parse, urllib.error
from pathlib import Path
from local_env import read_env
ROOT=Path(__file__).resolve().parents[1]
def main():
    env=read_env(ROOT/'.env');base=env.get('KEYCLOAK_PUBLIC_URL','http://localhost:8180')
    data=urllib.parse.urlencode({'client_id':'admin-cli','grant_type':'password','username':'admin','password':env['KEYCLOAK_ADMIN_PASSWORD']}).encode()
    try:
        with urllib.request.urlopen(base+'/realms/master/protocol/openid-connect/token',data=data,timeout=30) as r:token=json.load(r)['access_token']
        realm=json.loads((ROOT/'.local-run/keycloak/ebank-realm.json').read_text())
        for client in realm['clients']:
            url=base+'/admin/realms/ebank/clients'
            headers={'Authorization':'Bearer '+token,'Content-Type':'application/json'}
            with urllib.request.urlopen(urllib.request.Request(url+'?clientId='+client['clientId'],headers=headers),timeout=30) as r:found=json.load(r)
            if not found:raise RuntimeError('Client OIDC absent')
            with urllib.request.urlopen(urllib.request.Request(url+'/'+found[0]['id'],headers=headers,method='PUT',data=json.dumps(client).encode()),timeout=30):pass
    except Exception:
        raise SystemExit('Configuration OIDC non synchronisée. Vérifier Keycloak et son mot de passe administrateur local.') from None
    print('Clients OIDC synchronisés ; comptes existants conservés.')
if __name__=='__main__':main()
