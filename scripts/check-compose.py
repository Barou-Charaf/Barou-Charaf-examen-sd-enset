#!/usr/bin/env python3
"""Contrôle HTTP du déploiement ; --exercise-api crée des données de démonstration."""
import argparse
import json
import time
import urllib.error
import urllib.request


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--url', default='http://127.0.0.1:18080')
    parser.add_argument('--exercise-api', action='store_true')
    args = parser.parse_args()

    def request(path, body=None, method=None):
        req = urllib.request.Request(args.url.rstrip('/') + path,
            data=None if body is None else json.dumps(body).encode(), method=method,
            headers={'Content-Type': 'application/json'})
        try:
            with urllib.request.urlopen(req, timeout=20) as response:
                raw = response.read()
                return response.status, json.loads(raw) if raw else None
        except urllib.error.HTTPError as error:
            return error.code, None

    def eventually(check):
        deadline = time.monotonic() + 120
        while time.monotonic() < deadline:
            try:
                result = check()
                if result:
                    return result
            except (OSError, ValueError, KeyError, TypeError):
                pass
            time.sleep(2)
        raise AssertionError('Délai de vérification dépassé')

    with urllib.request.urlopen(args.url, timeout=20) as response:
        assert response.status == 200 and b'<div id="root"' in response.read()
    print('Frontend : HTML React servi', flush=True)
    for path in ['/api/beneficiaries', '/api/transfers']:
        eventually(lambda: request(path)[0] == 200)
        print(f'Gateway : GET {path} = 200', flush=True)
    status = eventually(lambda: (lambda result: result[1] if result[0] == 200 else None)(request('/api/chat/status')))
    assert status['readOnly'] and len(status['tools']) == 4, status
    print('Chatbot : quatre outils MCP connectés (aucun appel OpenAI)', flush=True)
    if args.exercise_api:
        code, result = request('/api/beneficiaries', {'firstName': 'Test', 'lastName': 'Docker',
            'rib': '123456789012345678901234', 'personType': 'PHYSICAL'})
        assert code == 201, code
        beneficiary = result['id']
        eventually(lambda: request('/api/beneficiaries/' + beneficiary)[0] == 200)
        body = {'beneficiaryId': beneficiary, 'sourceRib': '123456789012345678901234',
                'amount': 150, 'description': 'Vérification Docker Compose', 'type': 'NORMAL'}
        code, result = request('/api/transfers', body)
        assert code == 201, code
        transfer = result['id']
        assert request(f'/api/transfers/{transfer}/status', {'status': 'EXECUTED'}, 'PATCH')[0] == 204
        eventually(lambda: (lambda result: result[0] == 200 and result[1]['status'] == 'EXECUTED')(request('/api/transfers/' + transfer)))
        assert request(f'/api/transfers/{transfer}/status', {'status': 'CANCELED'}, 'PATCH')[0] == 409
        assert request('/api/transfers', body | {'amount': 100})[0] == 400
        print('Parcours métier : créations 201, exécution 204, état EXECUTED, refus 409/400', flush=True)
    print('DEPLOYMENT CHECKS PASSED', flush=True)


if __name__ == '__main__':
    main()
