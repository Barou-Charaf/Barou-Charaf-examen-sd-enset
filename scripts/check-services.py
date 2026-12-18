#!/usr/bin/env python3
"""Health checks for the local stack; optional authenticated demonstration."""
import argparse,json,subprocess,urllib.request
from pathlib import Path
p=argparse.ArgumentParser(description=__doc__);p.add_argument('--exercise-api',action='store_true');args=p.parse_args()
for port in [8888,8761,8080,8081,8082,8083,8084,8085]:
    with urllib.request.urlopen(f'http://localhost:{port}/actuator/health',timeout=10) as response:
        assert json.load(response)['status']=='UP'
    print(f'UP : {port}')
if args.exercise_api:subprocess.run(['python3',str(Path(__file__).with_name('demo-scenarios.py'))],check=True)
