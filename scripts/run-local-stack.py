#!/usr/bin/env python3
"""Lance la pile locale au premier plan ; Ctrl+C arrête ses applications Java."""
import argparse
import json
import os
from pathlib import Path
import signal
import socket
import subprocess
import time
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
SERVICES = [('config-service', 8888), ('discovery-service', 8761),
            ('beneficiary-service', 8081), ('transfer-service', 8082),
            ('chat-bot-service', 8083), ('gateway-service', 8080)]


def wait_ready(process, name, port):
    deadline = time.monotonic() + 240
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError(f'{name} arrêté : consulter .local-run/{name}.log')
        try:
            with urllib.request.urlopen(f'http://localhost:{port}/actuator/health', timeout=3) as response:
                if json.load(response)['status'] == 'UP':
                    print(f'{name} : UP (port {port})', flush=True)
                    return
        except (OSError, ValueError):
            pass
        time.sleep(1)
    raise RuntimeError(f'{name} : délai de démarrage dépassé ; consulter son journal.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--no-build', action='store_true', help='Utiliser les JAR déjà compilés')
    args = parser.parse_args()
    # Ne jamais arrêter un processus utilisateur pour libérer un port.
    for name, port in SERVICES:
        with socket.socket() as connection:
            if connection.connect_ex(('127.0.0.1', port)) == 0:
                raise RuntimeError(f'Port {port} déjà occupé ({name}). Arrêter cette instance avant de lancer la pile.')
    if not args.no_build:
        subprocess.run(['mvn', '-B', '-DskipTests', 'package'], cwd=ROOT, check=True)
    for name, _ in SERVICES:
        if not (ROOT / name / 'target' / f'{name}-0.0.1-SNAPSHOT.jar').is_file():
            raise RuntimeError(f'JAR absent pour {name} : relancer sans --no-build.')
    subprocess.run([str(ROOT / 'beneficiary-service/scripts/run-docker.sh'), '--infra-only'], cwd=ROOT, check=True)
    secrets = dict(line.split('=', 1) for line in (ROOT / 'infrastructure/.env').read_text().splitlines() if '=' in line)
    password = secrets.get('DB_PASSWORD')
    if not password:
        raise RuntimeError('DB_PASSWORD absente du fichier infrastructure/.env')
    logs = ROOT / '.local-run'
    logs.mkdir(exist_ok=True)
    pid_file = logs / "launcher.pid"
    pid_file.write_text(str(os.getpid()) + "\n")
    children = []
    # Les paramètres métier sont isolés par processus, jamais transmis au Config Server.
    base_env = os.environ.copy()
    for key in ['DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'OPENAI_API_KEY']:
        base_env.pop(key, None)
    base_env.update(CONFIG_SERVER_URL='http://localhost:8888', EUREKA_URL='http://localhost:8761/eureka/',
                    CONFIG_REPO_LOCATIONS=(ROOT / 'config-repo').as_uri() + '/', AXON_SERVERS='localhost:18124')
    try:
        for index, (name, port) in enumerate(SERVICES):
            env = base_env.copy()
            if name in ['beneficiary-service', 'transfer-service']:
                db, db_port = ('beneficiaries', 15432) if name == 'beneficiary-service' else ('transfers', 15433)
                env.update(DB_URL=f'jdbc:postgresql://localhost:{db_port}/{db}', DB_USERNAME=db, DB_PASSWORD=password)
            # La clé n'est utile qu'au futur chatbot, jamais au serveur de configuration.
            if name == 'chat-bot-service' and os.environ.get('OPENAI_API_KEY'):
                env['OPENAI_API_KEY'] = os.environ['OPENAI_API_KEY']
            with (logs / f'{name}.log').open('w') as output:
                process = subprocess.Popen(['java', '-Xms64m', '-Xmx384m', '-jar',
                    str(ROOT / name / 'target' / f'{name}-0.0.1-SNAPSHOT.jar')], cwd=ROOT, env=env,
                    stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT)
            children.append((process, name, port))
            if index < 2:
                wait_ready(process, name, port)
        for process, name, port in children[2:]:
            wait_ready(process, name, port)
        print('Pile démarrée. Eureka peut nécessiter quelques secondes pour propager les inscriptions. Ctrl+C pour arrêter Java.', flush=True)
        while True:
            for process, name, _ in children:
                if process.poll() is not None:
                    raise RuntimeError(f'{name} arrêté ; consulter son journal.')
            time.sleep(2)
    finally:
        for process, _, _ in reversed(children):
            if process.poll() is None:
                process.terminate()
        for process, _, _ in children:
            try:
                process.wait(timeout=30)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
        pid_file.unlink(missing_ok=True)
        print('Applications Java arrêtées. Les conteneurs et leurs volumes sont conservés.', flush=True)


if __name__ == '__main__':
    signal.signal(signal.SIGTERM, lambda *_: (_ for _ in ()).throw(KeyboardInterrupt()))
    try:
        main()
    except KeyboardInterrupt:
        pass
    except (RuntimeError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error))
