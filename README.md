# POC bancaire distribué — ENSET

Java 17, Maven, Spring Boot 3.5.16, Spring Cloud 2025.0.3 et Axon 4.12.3.
Les bénéficiaires et virements sont implémentés. Le chatbot utilise MCP en lecture seule.
L'interface React permet de gérer les opérations et de consulter l'assistant via
la Gateway. Eureka, Config Server et la Gateway sont activés.

## Démarrer toute la pile locale

Prérequis : Java 17, Maven, Python 3, Docker et Docker Compose.
Depuis la racine du dépôt, après avoir arrêté les anciennes instances Java :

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

## Configuration et découverte

- Config Server : `http://localhost:8888/gateway-service/default`.
- Eureka : `http://localhost:8761/`.
- Gateway : `http://localhost:8080/api/beneficiaries` et `/api/transfers`.
- Services directs : bénéficiaires 8081, virements 8082, chatbot 8083.
- Axon : interface 18024, gRPC 18124. PostgreSQL : 15432 et 15433.

## Interface React

Une fois la pile backend démarrée, ouvrir un deuxième terminal :

```bash
cd frontend
npm ci
npm run dev
```

Interface : http://localhost:5173. Le serveur de développement transmet `/api`
à la Gateway sur le port 8080. Aucune clé OpenAI n'est requise dans le frontend.
Voir [le guide de l'interface](frontend/README.md) pour les tests, les limites et
la prévisualisation du build. Le lanceur Python démarre les services Java ; le
frontend se lance séparément.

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

Les ports et les configurations sont destinés au développement local. La sécurité
et le déploiement de production feront l'objet de leurs étapes dédiées.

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

## Tester manuellement avec Swagger UI

- Bénéficiaires : http://localhost:8081/swagger-ui/index.html
- Virements : http://localhost:8082/swagger-ui/index.html
- OpenAPI JSON : `/v3/api-docs` sur chacun de ces deux ports.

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
