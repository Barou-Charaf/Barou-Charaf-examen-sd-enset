#!/usr/bin/env python3
"""Read-only Telegram bot verification; never prints its token or sends a message."""
import json,urllib.request
from pathlib import Path
from local_env import read_env
values=read_env(Path(__file__).resolve().parents[1]/'.env')
try:
    token=values['TELEGRAM_BOT_TOKEN']
    with urllib.request.urlopen('https://api.telegram.org/bot'+token+'/getMe',timeout=15) as response:data=json.load(response)
    assert data['ok'] and data['result']['is_bot']
    configured=values.get('TELEGRAM_BOT_USERNAME','').lstrip('@')
    assert data['result']['username'].lower()==configured.lower()
    with urllib.request.urlopen('https://api.telegram.org/bot'+token+'/getWebhookInfo',timeout=15) as response:hook=json.load(response)
    assert not hook['result']['url'], 'A webhook is configured; long polling is not available.'
except Exception:
    raise SystemExit('Vérification Telegram impossible : vérifier le token, le username et l’absence de webhook. Aucun message envoyé.') from None
print('Bot Telegram vérifié ; username cohérent ; aucun webhook. Aucun message envoyé.')
