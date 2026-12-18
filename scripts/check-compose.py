#!/usr/bin/env python3
"""Check the deployed Angular entry point and protected gateway."""
import argparse,subprocess,urllib.request,urllib.error
from pathlib import Path
p=argparse.ArgumentParser(description=__doc__);p.add_argument('--url',default='http://localhost:18080');p.add_argument('--exercise-api',action='store_true');args=p.parse_args()
with urllib.request.urlopen(args.url,timeout=10) as r:assert b'app-root' in r.read()
try:
    urllib.request.urlopen(args.url+'/api/credits',timeout=10)
    raise AssertionError('Anonymous credit access unexpectedly allowed')
except urllib.error.HTTPError as e:assert e.code==401
print('Frontend Angular disponible ; API protégée.')
if args.exercise_api:subprocess.run(['python3',str(Path(__file__).with_name('demo-scenarios.py')),'--url',args.url],check=True)
