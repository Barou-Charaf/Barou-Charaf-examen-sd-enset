#!/usr/bin/env python3
"""Compatibility launcher for an individual business service; Config/Eureka must be running."""
import argparse,os,subprocess
from pathlib import Path
from local_env import read_env
root=Path(__file__).resolve().parents[1]
p=argparse.ArgumentParser(description=__doc__);p.add_argument('service',choices=['beneficiary-service','transfer-service']);p.add_argument('--infra-only',action='store_true');p.add_argument('--no-build',action='store_true');args=p.parse_args()
subprocess.run(['python3',str(root/'scripts/init-local-env.py')],check=True)
subprocess.run(['docker','compose','--env-file',str(root/'.env'),'-f',str(root/'infrastructure/compose.yml'),'up','-d','--wait','--wait-timeout','600'],check=True)
subprocess.run(['python3',str(root/'scripts/init-axon.py')],check=True)
if args.infra_only:raise SystemExit(0)
if not args.no_build:subprocess.run(['mvn','-B','-pl',args.service,'-am','package','-DskipTests'],cwd=root,check=True)
secrets=read_env(root/'.env');db,port=('beneficiaries',15432) if args.service=='beneficiary-service' else ('transfers',15433)
env=os.environ.copy();env.update(DB_URL=f'jdbc:postgresql://localhost:{port}/{db}',DB_USERNAME=db,DB_PASSWORD=secrets['DB_PASSWORD'],AXON_SERVERS='localhost:18124',AXON_TOKEN=secrets['AXON_TOKEN'],MCP_PUBLIC_KEY_FILE=str(root/'.local-secrets/mcp-public.pem'),SERVER_ADDRESS='127.0.0.1',EUREKA_INSTANCE_IP_ADDRESS='127.0.0.1')
os.chdir(root);os.execvpe('java',['java','-Xms64m','-Xmx256m','-jar',str(root/args.service/'target'/f'{args.service}-0.0.1-SNAPSHOT.jar')],env)
