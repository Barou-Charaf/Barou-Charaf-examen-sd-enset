#!/usr/bin/env python3
"""Local operator test of signed MCP capabilities against the real credit service."""
import base64,json,subprocess,time,uuid,sys,importlib.util
from pathlib import Path
from local_env import read_env
ROOT=Path(__file__).resolve().parents[1]
spec=importlib.util.spec_from_file_location('scenarios',ROOT/'scripts/demo-scenarios.py');demo=importlib.util.module_from_spec(spec);spec.loader.exec_module(demo)
env=read_env(ROOT/'.env');issuer=env.get('KEYCLOAK_PUBLIC_URL','http://localhost:8180')+'/realms/ebank'
def subject(user,password):
    access=demo.login(user,password,issuer);part=access.split('.')[1];return json.loads(base64.urlsafe_b64decode(part+'='*(-len(part)%4)))['sub']
def b64(value):return base64.urlsafe_b64encode(value).rstrip(b'=').decode()
def capability(owner,scope,confirmation):
    now=int(time.time());claims={'iss':'ebank-chatbot','aud':'credit-mcp','sub':owner,'scope':scope,'iat':now,'exp':now+45,'jti':str(uuid.uuid4()),'amount':'4200.50','durationMonths':18,'confirmationId':confirmation}
    message=b64(json.dumps({'alg':'RS256','typ':'JWT'}).encode())+'.'+b64(json.dumps(claims).encode())
    signature=subprocess.run(['openssl','dgst','-sha256','-sign',str(ROOT/'.local-secrets/mcp-private.pem')],input=message.encode(),capture_output=True,check=True).stdout
    return message+'.'+b64(signature)
def call(token,name,args):return demo.http('http://localhost:8084/mcp/credit',token,'POST',{'jsonrpc':'2.0','id':2,'method':'tools/call','params':{'name':name,'arguments':args}})
owner=subject('client1',env['DEMO_CLIENT_PASSWORD']);other=subject('client2',env['DEMO_CLIENT2_PASSWORD']);confirmation=str(uuid.uuid4());token=capability(owner,'credit.submit',confirmation)
assert call(token,'submit_credit',{'amount':1,'durationMonths':18})[0]==403
assert 'error' in call(token,'submit_credit',{'amount':4200.50,'durationMonths':18,'ownerId':other})[1]
refs=[]
for _ in range(2):
    status,result=call(token,'submit_credit',{'amount':4200.50,'durationMonths':18});assert status==200 and result['result']['isError'] is False,(status,result)
    refs.append(json.loads(result['result']['content'][0]['text'])['reference'])
assert refs[0]==refs[1]
def rows(person):
    status,result=call(capability(person,'credit.read',confirmation),'track_credits',{});assert status==200 and result['result']['isError'] is False
    return json.loads(result['result']['content'][0]['text'])
demo.eventually(lambda:rows(owner),lambda r:sum(x['reference']==refs[0] for x in r)==1)
assert all(x['reference']!=refs[0] for x in rows(other))
print('OK : MCP réel, paramètres liés, identité imposée, confirmation idempotente, suivi isolé.')
print('Référence MCP : '+refs[0])
