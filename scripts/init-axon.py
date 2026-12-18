#!/usr/bin/env python3
"""Register the application token without exposing credentials in output."""
import argparse, os, subprocess
from pathlib import Path
from local_env import read_env
ROOT = Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser(); p.add_argument('--full', action='store_true'); args = p.parse_args()
values = read_env(ROOT/'.env'); values.update({k:v for k,v in os.environ.items() if k in values})
compose = ['docker','compose','--env-file',str(ROOT/'.env'),'-f',str(ROOT/('compose.yml' if args.full else 'infrastructure/compose.yml'))]
# Tokens are passed on stdin to a shell in the trusted local container; never logged.
script = 'read -r token\njava -jar /axonserver/axonserver-cli.jar register-application -a ebank -r USE_CONTEXT@default -T "$token" -t "$(cat /axonserver/config/system.token)"\n'
proc = subprocess.run(compose+['exec','-T','axonserver','sh','-c',script],input=values['AXON_TOKEN']+'\n',text=True,capture_output=True)
output = proc.stdout + proc.stderr
if proc.returncode or ('Error' in output and 'already exists' not in output):
    raise SystemExit('Échec de l’enregistrement Axon ; vérifier le conteneur et ses droits (sortie contenant des secrets masquée).')
print('Accès Axon applicatif initialisé.')
