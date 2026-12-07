#!/usr/bin/env python3
"""Contrôles MCP réels en lecture seule, sans clé OpenAI."""
import json
import urllib.request


def post(port,payload,session=None,version=None):
    headers={'Content-Type':'application/json','Accept':'application/json, text/event-stream'}
    if session:headers['Mcp-Session-Id']=session
    if version:headers['MCP-Protocol-Version']=version
    req=urllib.request.Request(f'http://localhost:{port}/mcp',data=json.dumps(payload).encode(),headers=headers)
    with urllib.request.urlopen(req,timeout=25) as response:
        raw=response.read().decode();session=response.headers.get('Mcp-Session-Id',session)
        if not raw:return None,session
        if response.headers.get('Content-Type','').startswith('text/event-stream'):
            values=[json.loads(line[5:].strip()) for line in raw.splitlines() if line.startswith('data:')]
            return next(v for v in values if v.get('id')==payload.get('id')),session
        return json.loads(raw),session


for port,expected in [(8081,{'list_beneficiaries','get_beneficiary'}),(8082,{'list_transfers','get_transfer'})]:
    result,session=post(port,{'jsonrpc':'2.0','id':1,'method':'initialize','params':{'protocolVersion':'2025-03-26','capabilities':{},'clientInfo':{'name':'examinsd-check','version':'1.0'}}})
    version=result['result']['protocolVersion']
    post(port,{'jsonrpc':'2.0','method':'notifications/initialized'},session,version)
    result,_=post(port,{'jsonrpc':'2.0','id':2,'method':'tools/list'},session,version)
    names={tool['name'] for tool in result['result']['tools']}
    assert names==expected,names
    for i,name in enumerate(sorted(names),3):
        arguments={} if name.startswith('list_') else {'id':'00000000-0000-0000-0000-000000000000'}
        result,_=post(port,{'jsonrpc':'2.0','id':i,'method':'tools/call','params':{'name':name,'arguments':arguments}},session,version)
        assert 'error' not in result and not result['result'].get('isError',False),result
        content=json.loads(next(item['text'] for item in result['result']['content'] if item['type']=='text'))
        if name.startswith('get_'):
            assert content['found'] is False and content['item'] is None,content
        else:
            assert content['limit']==50 and len(content['items'])<=50 and content['total']>=len(content['items']),content
            if content['items']:
                first=content['items'][0]
                get_name='get_beneficiary' if port==8081 else 'get_transfer'
                detail,_=post(port,{'jsonrpc':'2.0','id':20,'method':'tools/call','params':{'name':get_name,'arguments':{'id':first['id']}}},session,version)
                assert 'error' not in detail and not detail['result'].get('isError',False),detail
                item=json.loads(next(part['text'] for part in detail['result']['content'] if part['type']=='text'))
                assert item['found'] and item['item']==first,item
                print(f'MCP {port} : détail existant cohérent avec la liste',flush=True)
        print(f'MCP {port} : {name} appelé avec succès',flush=True)
    result,_=post(port,{'jsonrpc':'2.0','id':10,'method':'tools/call','params':{'name':'create_transfer','arguments':{}}},session,version)
    assert 'error' in result or result['result'].get('isError'),result
    print(f'MCP {port} : aucun outil d’écriture disponible',flush=True)
with urllib.request.urlopen('http://localhost:8080/api/chat/status',timeout=25) as response:
    status=json.load(response)
assert status['readOnly'] and len(status['tools'])==4,status
print('Chatbot : quatre outils MCP connectés ; OpenAI configuré =',status['openAiConfigured'])
print('MCP CHECKS PASSED')
