# Assistant bancaire MCP

Le chatbot Spring AI consulte quatre outils MCP en lecture seule via Streamable
HTTP : `list_beneficiaries`, `get_beneficiary`, `list_transfers`, `get_transfer`.
Les serveurs sont les services métier, endpoint `/mcp`, qui lisent uniquement
leurs projections. Les listes retournent au maximum 50 éléments et le total.
Une projection peut être en retard. Aucune commande bancaire n'est exposée.

## Démarrage et clé

Depuis la racine, arrêter le lanceur existant puis saisir une nouvelle clé
localement, sans la publier ni la mettre dans une commande enregistrée :

```bash
kill "$(cat .local-run/launcher.pid)"
read -rs -p 'Clé OpenAI : ' OPENAI_API_KEY
export OPENAI_API_KEY
echo
python3 scripts/run-local-stack.py
```

Attendre l'arrêt des anciennes instances avant de relancer. Le lanceur attend
les deux services métier avant de démarrer le client MCP. La clé est transmise
uniquement au chatbot. Elle n'est pas placée dans Config Server ou les sources.
Sans clé, le service démarre, le statut MCP reste consultable, mais les questions
retournent 503 `OPENAI_NOT_CONFIGURED`. Aucun texte simulé n'est servi en production.
Le modèle par défaut est `gpt-4o-mini`, configurable par `OPENAI_MODEL`.
L'utilisation réelle envoie la question et les résultats d'outils utiles à OpenAI.

## API et Swagger

Swagger : http://localhost:8083/swagger-ui/index.html

```bash
curl http://localhost:8080/api/chat/status
curl -X POST http://localhost:8080/api/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"Liste les virements et leurs états."}'
```

Réponse : `{"answer":"..."}`. Chaque question est indépendante, sans mémoire
conversationnelle. La taille maximale d'une question est 2000 caractères.
Les erreurs du fournisseur ou de MCP donnent une réponse 503 explicite, sans
retourner les détails internes ni les secrets. Un refus de modification est
également demandé au modèle ; la garantie de lecture seule vient surtout de
l'absence de tout outil d'écriture. Les sorties d'outils sont traitées comme des
données, jamais comme des instructions. L'authentification reste à l'étape sécurité.

## Vérification

```bash
mvn -pl beneficiary-service,transfer-service,chat-bot-service -am verify
python3 scripts/check-mcp.py
```

Les tests Java vérifient la clé absente, la validation HTTP et le cycle d'appel
outil avec un fournisseur compatible OpenAI simulé localement. Le script effectue
l'initialisation MCP, la découverte et les appels des quatre outils sur les vrais
services, puis vérifie que les outils d'écriture sont absents. Ces vérifications
ne prouvent pas un appel OpenAI réel avec une clé et un quota valides.
