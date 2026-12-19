#!/usr/bin/env python3
"""Collect bounded Compose diagnostics while redacting local credentials."""
import os
import re
import subprocess
from pathlib import Path

from local_env import read_env

ROOT = Path(__file__).resolve().parents[1]


def main():
    values = read_env(ROOT / '.env')
    values.update({k: v for k, v in os.environ.items()
                   if any(word in k for word in ('PASSWORD', 'TOKEN', 'SECRET', 'API_KEY', 'OPEN_AI_API'))})
    secrets = sorted({v for k, v in values.items() if len(v) >= 8 and
                      any(word in k for word in ('PASSWORD', 'TOKEN', 'SECRET', 'API_KEY', 'OPEN_AI_API'))},
                     key=len, reverse=True)
    output = ROOT / '.local-run/ci-diagnostics'
    output.mkdir(parents=True, exist_ok=True)
    compose = ['docker', 'compose', '--env-file', str(ROOT / '.env'), '-f', str(ROOT / 'compose.yml')]
    commands = {
        'containers.txt': ['ps', '--all'],
        'services.log': ['logs', '--no-color', '--tail=300', 'credit-service', 'notification-service',
                         'kafka', 'gateway-service'],
        'outbox.txt': ['exec', '-T', 'credits-postgres', 'psql', '-U', 'credits', '-d', 'credits',
                       '-c', 'select topic, published, count(*) from credit_outbox group by topic, published;'],
        'notifications.txt': ['exec', '-T', 'notifications-postgres', 'psql', '-U', 'notifications',
                              '-d', 'notifications', '-c', 'select status, count(*) from credit_notification group by status;'],
    }
    for name, args in commands.items():
        try:
            result = subprocess.run(compose + args, cwd=ROOT, capture_output=True, text=True, timeout=45)
            text = result.stdout + result.stderr
        except (OSError, subprocess.TimeoutExpired):
            text = 'Diagnostic command unavailable or timed out.\n'
        for value in secrets:
            text = text.replace(value, '[REDACTED]')
        text = re.sub(r'(?i)(Bearer\s+)\S+', r'\1[REDACTED]', text)
        text = re.sub(r'\b\d{6,}:[A-Za-z0-9_-]{30,}', '[REDACTED]', text)
        (output / name).write_text(text)
        print('Collected ' + name)


if __name__ == '__main__':
    main()
