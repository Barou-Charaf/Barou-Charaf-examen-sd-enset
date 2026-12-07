#!/usr/bin/env python3
"""Vérifie Config Server, Eureka et les routes ; --exercise-api crée des données de test."""
import argparse
import json
import time
import urllib.error
import urllib.request


def request(port, path, body=None, method=None):
    req = urllib.request.Request(f'http://localhost:{port}{path}',
        data=None if body is None else json.dumps(body).encode(),
        headers={'Accept': 'application/json', 'Content-Type': 'application/json'}, method=method)
    try:
        with urllib.request.urlopen(req, timeout=25) as response:
            data = response.read()
            return response.status, json.loads(data) if data else None
    except urllib.error.HTTPError as error:
        return error.code, error.read().decode()


def eventually(check, label, timeout=120):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            value = check()
            if value:
                print(label, flush=True)
                return value
        except (OSError, KeyError, TypeError):
            pass
        time.sleep(2)
    raise AssertionError(f'Délai dépassé : {label}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--exercise-api', action='store_true')
    args = parser.parse_args()
    for port in [8888, 8761, 8080, 8081, 8082, 8083]:
        status, health = request(port, '/actuator/health')
        assert status == 200 and health['status'] == 'UP', (port, status, health)
    status, config = request(8888, '/gateway-service/default')
    assert status == 200 and any(p['source'].get('spring.cloud.gateway.server.webflux.routes[0].uri') == 'lb://beneficiary-service' for p in config['propertySources']), config
    print('Config Server : routes centralisées disponibles', flush=True)
    for port in [8761, 8080, 8081, 8082, 8083]:
        status, info = request(port, '/actuator/info')
        assert status == 200 and info['configuration']['source'] == 'central-config-repo', (port, info)
    print('Configuration distante chargée par les cinq clients', flush=True)
    expected = {'CONFIG-SERVICE', 'GATEWAY-SERVICE', 'BENEFICIARY-SERVICE', 'TRANSFER-SERVICE', 'CHAT-BOT-SERVICE'}
    def registered():
        status, body = request(8761, '/eureka/apps')
        if status != 200:
            return False
        apps = body['applications'].get('application', [])
        if isinstance(apps, dict):
            apps = [apps]
        up = set()
        for app in apps:
            instances = app.get('instance', [])
            if isinstance(instances, dict):
                instances = [instances]
            if any(i['status'] == 'UP' for i in instances):
                up.add(app['name'])
        return expected <= up
    eventually(registered, 'Eureka : cinq applications enregistrées UP')
    for path in ['/api/beneficiaries', '/api/transfers']:
        eventually(lambda: request(8080, path)[0] == 200, f'Gateway : GET {path} = 200')
    assert request(8080, '/not-a-route')[0] == 404
    print('Gateway : chemin non routé = 404', flush=True)
    if args.exercise_api:
        status, result = request(8080, '/api/beneficiaries', {'lastName': 'Gateway', 'firstName': 'Test',
            'rib': '123456789012345678901234', 'personType': 'PHYSICAL'})
        assert status == 201, (status, result)
        beneficiary = result['id']
        eventually(lambda: request(8080, '/api/beneficiaries/' + beneficiary)[0] == 200, 'Gateway : création bénéficiaire 201 puis lecture 200')
        payload = dict(beneficiaryId=beneficiary, sourceRib='123456789012345678901234', amount=101,
                       description='Test routage étape 5', type='NORMAL')
        status, result = request(8080, '/api/transfers', payload)
        assert status == 201, (status, result)
        transfer = result['id']
        status, result = request(8080, f'/api/transfers/{transfer}/status', {'status': 'EXECUTED'}, 'PATCH')
        assert status == 204, (status, result)
        def executed():
            code, view = request(8080, f'/api/transfers/{transfer}')
            return code == 200 and view['status'] == 'EXECUTED'
        eventually(executed, 'Gateway : création virement 201, exécution 204, lecture EXECUTED')
        assert request(8080, f'/api/transfers/{transfer}/status', {'status': 'CANCELED'}, 'PATCH')[0] == 409
        assert request(8080, '/api/transfers', payload | {'amount': 100})[0] == 400
        print('Gateway : erreurs métier conservées (409 et 400)', flush=True)
    print('CHECKS PASSED', flush=True)


if __name__ == '__main__':
    main()
