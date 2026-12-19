#!/usr/bin/env python3
"""Exercise local demo accounts and real gateway; never prints tokens or passwords."""
import argparse, json, os, time, urllib.request, urllib.error, urllib.parse, uuid
from pathlib import Path
from local_env import read_env
ROOT=Path(__file__).resolve().parents[1]

def http(url, token=None, method='GET', data=None, headers=None):
    hdr={'Accept':'application/json',**(headers or {})}
    if token: hdr['Authorization']='Bearer '+token
    if data is not None: hdr['Content-Type']='application/json'
    req=urllib.request.Request(url,data=None if data is None else json.dumps(data).encode(),headers=hdr,method=method)
    try:
        with urllib.request.urlopen(req,timeout=60) as r:
            raw=r.read();return r.status,json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        raw=e.read()
        try:value=json.loads(raw)
        except ValueError:value=None
        return e.code,value

def login(username,password,issuer):
    data=urllib.parse.urlencode({'grant_type':'password','client_id':'ebank-demo-cli','username':username,'password':password}).encode()
    try:
        with urllib.request.urlopen(issuer+'/protocol/openid-connect/token',data=data,timeout=30) as r:return json.load(r)['access_token']
    except Exception:raise RuntimeError('Connexion Keycloak impossible pour '+username) from None

def eventually(action,condition=lambda x:x[0]==200,seconds=60,description='Projection'):
    deadline=time.monotonic()+seconds
    value=None
    while time.monotonic()<deadline:
        value=action()
        if condition(value):return value
        time.sleep(1)
    status=value[0] if value is not None else 'aucune réponse'
    count=len(value[1]) if value is not None and isinstance(value[1],list) else 'non applicable'
    raise AssertionError(f'{description} indisponible après {seconds}s (HTTP={status}, éléments={count})')

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--url',default='http://localhost:8080');args=p.parse_args()
    env=read_env(ROOT/'.env');issuer=env.get('KEYCLOAK_PUBLIC_URL','http://localhost:8180')+'/realms/ebank'
    client=login('client1',env['DEMO_CLIENT_PASSWORD'],issuer);other=login('client2',env['DEMO_CLIENT2_PASSWORD'],issuer);advisor=login('advisor',env['DEMO_ADVISOR_PASSWORD'],issuer)
    base=args.url.rstrip('/')+'/api'
    eventually(lambda:http(base+'/credits',client))
    eventually(lambda:http(base+'/chat/status',client),lambda v:v[0]==200 and len(v[1].get('tools',[]))==4,seconds=180)
    assert http(base+'/credits')[0]==401
    assert http(base+'/advisor/credits',client)[0]==403
    key=str(uuid.uuid4());body={'amount':15000,'durationMonths':24}
    status,created=http(base+'/credits',client,'POST',body,{'Idempotency-Key':key});assert status==201,(status,created)
    ref=created['reference'];assert http(base+'/credits',client,'POST',body,{'Idempotency-Key':key})[1]['reference']==ref
    eventually(lambda:http(base+'/credits/'+ref,client))
    assert http(base+'/credits/'+ref,other)[0]==404
    decision={'status':'ACCEPTED','reason':'Démonstration : revenus et durée validés'}
    assert http(base+'/advisor/credits/'+ref+'/decision',client,'PATCH',decision)[0]==403
    assert http(base+'/advisor/credits/'+ref+'/decision',advisor,'PATCH',decision)[0]==204
    eventually(lambda:http(base+'/credits/'+ref,client),lambda v:v[0]==200 and v[1]['status']=='ACCEPTED')
    _,notes=eventually(lambda:http(base+'/notifications',client),lambda v:v[0]==200 and any(n['reference']==ref for n in v[1]),description='Notification Kafka ACCEPTED')
    note=next(n for n in notes if n['reference']==ref)
    assert http(base+'/notifications/'+note['eventId']+'/read',other,'PATCH')[0]==404
    assert http(base+'/notifications/'+note['eventId']+'/read',client,'PATCH')[0]==204
    _,others=http(base+'/notifications',other);assert all(n['reference']!=ref for n in others)
    decision['status']='REJECTED';assert http(base+'/advisor/credits/'+ref+'/decision',advisor,'PATCH',decision)[0]==409
    _,dashboard=http(base+'/advisor/credits',advisor);assert dashboard['averageDecisionSeconds'] is not None
    assert http(base+'/telegram',advisor)[0]==403
    rejected_status,rejected=http(base+'/credits',client,'POST',{'amount':5000,'durationMonths':12},{'Idempotency-Key':str(uuid.uuid4())})
    assert rejected_status==201
    rejected_ref=rejected['reference'];eventually(lambda:http(base+'/credits/'+rejected_ref,client))
    assert http(base+'/advisor/credits/'+rejected_ref+'/decision',advisor,'PATCH',{'status':'REJECTED','reason':'Démonstration : justificatifs insuffisants'})[0]==204
    eventually(lambda:http(base+'/notifications',client),lambda v:v[0]==200 and sum(n['reference']==rejected_ref and n['status']=='REJECTED' for n in v[1])==1,description='Notification Kafka REJECTED unique')
    # Existing CQRS flows remain functional through the secured gateway.
    _,beneficiary=http(base+'/beneficiaries',client,'POST',{'firstName':'Demo','lastName':'Integration','rib':'123456789012345678901234','personType':'PHYSICAL'})
    bid=beneficiary['id'];eventually(lambda:http(base+'/beneficiaries/'+bid,client))
    status,transfer=http(base+'/transfers',client,'POST',{'beneficiaryId':bid,'sourceRib':'123456789012345678901234','amount':150,'description':'Validation de non-régression','type':'NORMAL'});assert status==201,(status,transfer)
    tid=transfer['id'];eventually(lambda:http(base+'/transfers/'+tid,client))
    assert http(base+'/transfers/'+tid+'/status',client,'PATCH',{'status':'EXECUTED'})[0]==204
    eventually(lambda:http(base+'/transfers/'+tid,client),lambda v:v[0]==200 and v[1]['status']=='EXECUTED')
    status,chat=http(base+'/chat/status',client);assert status==200 and len(chat['tools'])==4,(status,chat)
    print('OK : Keycloak, Gateway, crédit idempotent, isolation clients, décision conseiller, notification Kafka, bénéficiaire, virement et 4 outils MCP.')
    print('Crédit de démonstration : '+ref)
if __name__=='__main__':main()
