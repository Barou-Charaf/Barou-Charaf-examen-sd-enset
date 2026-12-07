# POC bancaire distribué — ENSET

Java 17, Maven, Spring Boot 3.5.16, Spring Cloud 2025.0.3 et Axon 4.12.3.
Les bénéficiaires et virements sont implémentés. Le chatbot utilise MCP en lecture seule.
L'interface React permet de gérer les opérations et de consulter l'assistant via
la Gateway. Eureka, Config Server et la Gateway sont activés.
La conteneurisation complète et un pipeline GitHub Actions sont définis.
La sécurité fait l'objet d'une proposition documentée, non implémentée.

## Prérequis et modes de démarrage

- Java 17 et Maven pour les services Spring Boot.
- Node.js 22.12 ou supérieur et npm pour React (Node 24 utilisé en CI).
- Python 3 pour les scripts de lancement et de vérification.
- Docker et Docker Compose prenant en charge `up --wait`.
- Google Chrome pour les tests Playwright ; installation possible avec
  `npx playwright install --with-deps chrome` depuis `frontend/` après `npm ci`.

Les commandes suivantes s'exécutent depuis la racine du dépôt, sauf indication
contraire. Choisir le mode adapté :

| Mode | Applications | Infrastructure | Interface web |
| --- | --- | --- | --- |
| Développement local | Java sur l'hôte, React avec Vite | `infrastructure/compose.yml` | http://localhost:5173 |
| Docker complet | Dix conteneurs, dont React servi par Nginx | `compose.yml` à la racine | http://localhost:18080 |

Ces modes utilisent des projets et volumes distincts. Les données ne sont pas
partagées automatiquement. Éviter de lancer les deux piles complètes en même
temps sur une machine disposant de peu de mémoire.

## Démarrer le backend en développement local

Après avoir arrêté les anciennes instances Java :

```bash
python3 scripts/run-local-stack.py
```

Le lanceur compile les JAR (sans exécuter les tests), démarre l'infrastructure
Docker puis Config Server, Eureka et les quatre clients. Il attend les états
`UP`. Il refuse de démarrer si un port est occupé, sans arrêter d'autres processus.
Après compilation préalable, `--no-build` réutilise les JAR.
Les journaux sont dans `.local-run/`, ignoré par Git. Ctrl+C arrête les processus
Java du lanceur ; les conteneurs et volumes restent disponibles. Si le lanceur
fonctionne en arrière-plan, `kill "$(cat .local-run/launcher.pid)"` arrête ses
applications proprement. Pour arrêter aussi les conteneurs :

```bash
docker compose --env-file infrastructure/.env -f infrastructure/compose.yml stop
```

`infrastructure/.env` contient le secret PostgreSQL généré localement et ignoré
par Git. Aucun secret n'est placé dans `config-repo/`. Config Server ne reçoit
pas le mot de passe de la base ni la clé OpenAI avec ce lanceur.

## Adresses en développement local

- Config Server : `http://localhost:8888/gateway-service/default`.
- Eureka : `http://localhost:8761/`.
- Gateway : `http://localhost:8080/api/beneficiaries` et `/api/transfers`.
- Services directs : bénéficiaires 8081, virements 8082, chatbot 8083.
- Axon : interface 18024, gRPC 18124. PostgreSQL : 15432 et 15433.

## Interface React

Une fois la pile backend démarrée, ouvrir un deuxième terminal :

```bash
npm --prefix frontend ci
npm --prefix frontend run dev
```

Interface : http://localhost:5173. Le serveur de développement transmet `/api`
à la Gateway sur le port 8080. Aucune clé OpenAI n'est requise dans le frontend.
Voir [le guide de l'interface](frontend/README.md) pour les tests, les limites et
la prévisualisation du build. Le lanceur Python démarre les services Java ; le
frontend se lance séparément.

## Déployer la pile Docker complète

```bash
./scripts/deploy-local.sh
```

Le script initialise le secret PostgreSQL local si nécessaire, compile les JAR
et React, construit les sept images applicatives, démarre les dix conteneurs,
attend leur santé puis vérifie les lectures HTTP. La compilation de ce script
n'exécute pas les tests unitaires ; utiliser les commandes de vérification ou le CI.
Le démarrage peut prendre plusieurs minutes.

Après construction des images, les réutiliser avec :

```bash
./scripts/deploy-local.sh --no-build
```

Ouvrir [l'interface Docker](http://localhost:18080) une fois la pile prête.
Seul Nginx publie un port sur l'hôte ; `/api/` est transmis à la Gateway dans
le réseau Docker. Les adresses directes des services listées plus haut concernent
le mode de développement local.

```bash
docker compose --env-file infrastructure/.env -f compose.yml ps
python3 scripts/check-compose.py

# Arrêter uniquement cette pile, en conservant les données
docker compose --env-file infrastructure/.env -f compose.yml down
```

Les Dockerfiles empaquettent des artefacts déjà compilés. Un `docker compose build`
manuel nécessite donc les JAR et `frontend/dist/`. Voir [le guide DevOps](infrastructure/DEVOPS.md)
pour les paramètres, les journaux et les détails du déploiement.

## Fonctionnement des services techniques

Config Server utilise le profil `native` et lit `config-repo/`. Le lanceur fournit
un chemin absolu ; les valeurs par défaut couvrent un démarrage Maven depuis la
racine ou un module. Les applications clientes importent obligatoirement Config
Server (`CONFIG_SERVER_URL`) ; un serveur indisponible fait échouer leur démarrage.
Eureka est localisé par `EUREKA_URL`. Config Server utilise sa propre configuration
locale pour éviter une dépendance circulaire de démarrage et s'enregistre ensuite
auprès d'Eureka. Le serveur Eureka ne s'enregistre pas lui-même.

Les routes explicites de la Gateway utilisent `lb://beneficiary-service`,
`lb://transfer-service` et `lb://chat-bot-service`. La découverte automatique de
routes est désactivée par défaut : les endpoints administratifs des services ne
sont pas exposés via ces routes. La route `/api/chat/**` expose le chatbot en lecture seule.

La propriété distante `info.configuration.source` apparaît dans `/actuator/info`
des cinq clients et prouve le chargement de la configuration centralisée.
Les changements de configuration nécessitent un redémarrage des clients ; aucun
rafraîchissement dynamique n'est implémenté. Eureka conserve des caches : après
un lancement ou un arrêt, le routage peut mettre quelques secondes à converger.

Les ports et les configurations actuels sont destinés au POC. Le pipeline décrit
plus bas déploie un environnement de validation temporaire ; aucun environnement
de production n'est configuré.

## Vérification

```bash
mvn verify
python3 scripts/check-services.py
```

Pour tester aussi les écritures à travers la Gateway (crée un bénéficiaire et un
virement de démonstration, puis exécute ce virement) :

```bash
python3 scripts/check-services.py --exercise-api
```

Le contrôle vérifie les six états de santé, la configuration distante, les cinq
inscriptions Eureka, les lectures via la Gateway et, avec l'option, la conservation
des réponses 201, 204, 400 et 409. Les tests métier Maven utilisent H2 et ne nécessitent
ni Config Server, ni Eureka, ni Axon Server.

Compiler et tester l'interface avec des API simulées :

```bash
npm --prefix frontend ci
npm --prefix frontend run build
npm --prefix frontend test -- tests/app.spec.js
```

Tester le parcours navigateur réel avec le backend local démarré :

```bash
LIVE_API=1 npm --prefix frontend test -- tests/live.spec.js
```

Ce parcours crée un bénéficiaire et un virement de démonstration de 150 DH, puis
exécute ce virement. Il n'envoie pas de question à OpenAI. Pour la pile Docker,
`python3 scripts/check-compose.py --exercise-api` effectue également des écritures
de démonstration. Les contrôles sans cette option sont en lecture seule.

## Tester manuellement avec Swagger UI

- Bénéficiaires : http://localhost:8081/swagger-ui/index.html
- Virements : http://localhost:8082/swagger-ui/index.html
- Chatbot : http://localhost:8083/swagger-ui/index.html
- OpenAPI JSON : `/v3/api-docs` sur chacun de ces trois ports.

Ces liens directs sont disponibles en mode de développement local.

Dans une opération, cliquer **Try it out**, adapter le JSON puis **Execute**.
Créer d'abord un bénéficiaire ; copier l'UUID retourné dans `beneficiaryId` du
POST virement. Les exemples préremplis sont valides, sauf cet UUID à remplacer.
Créer un virement de 150 DH, consulter son état PENDING, puis utiliser PATCH
avec EXECUTED. Un second changement doit retourner 409. Un montant de 100 DH
doit retourner 400. Patienter brièvement si la projection n'est pas encore à jour.
Pour les captures, garder visibles le corps de la requête, le code HTTP et le
corps de réponse. Les interfaces Swagger utilisent directement leur service ;
les routes métier de la Gateway restent disponibles sur le port 8080.

## Chatbot MCP

Voir [le guide du chatbot](chat-bot-service/README.md) pour la clé OpenAI, Swagger,
les requêtes et les limites. Vérification sans clé : `python3 scripts/check-mcp.py`.

Le chatbot peut démarrer sans clé : `GET /api/chat/status` indique l'état de
configuration et les quatre outils MCP disponibles. Une question envoyée sans
clé retourne `503 OPENAI_NOT_CONFIGURED`. Pour utiliser le modèle, définir
`OPENAI_API_KEY` dans le terminal de lancement puis redémarrer les services.
Les lanceurs transmettent cette variable uniquement au chatbot. Ne placer aucune
clé dans Git, le frontend ou une variable `VITE_*`.

Exemple de corps pour `POST /api/chat` dans Swagger :

```json
{
  "message": "Liste les virements enregistrés avec leur montant et leur statut."
}
```

Chaque question est indépendante. Les outils ne permettent aucune écriture et
les listes sont limitées à 50 résultats. Un appel réel transmet la question et
les résultats utiles à OpenAI ; la présence d'une clé ne garantit pas sa validité
ni la disponibilité du quota.

## Pipeline GitHub Actions

Le [workflow CI](.github/workflows/ci.yml) est déclenché par un push, une pull
request ou un lancement manuel. Il prévoit :

1. Les tests Java et la création des six JAR avec `mvn verify`.
2. Le build React et les tests navigateur avec API simulées.
3. La validation Compose et la construction des sept images taguées avec le SHA Git.
4. Le déploiement temporaire des dix conteneurs sur le runner GitHub.
5. Les contrôles HTTP et un parcours métier réel via Nginx et la Gateway.
6. La conservation des rapports, puis le nettoyage du déploiement CI.

Aucune clé OpenAI n'est utilisée par le workflow. Aucun registre d'images ni
serveur de production n'est configuré. Les images et les vérifications locales
ont été réalisées ; l'exécution distante du workflow et le déploiement complet
restent à valider. Consulter [le guide DevOps](infrastructure/DEVOPS.md).

## Sécurité et limites du POC

[SECURITY.md](SECURITY.md) présente la proposition demandée par l'examen :
Keycloak/OIDC, validation JWT, rôles, isolation des données par propriétaire,
protection des communications REST/Axon/MCP et gestion des secrets.

Ces mécanismes ne sont pas activés dans le code actuel : les API restent
accessibles sans authentification et les données ne sont pas isolées par client.
Les contrôles de RIB et de solde sont simulés ; aucun débit bancaire réel
n'est effectué. Le rapport, ses illustrations, les secrets et les fichiers de
compilation sont exclus de Git.
