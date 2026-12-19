# Atlas E-Bank — microservices distribués et agentiques

Projet ENSET étendu à partir du POC existant : les bénéficiaires, virements,
CQRS, Event Sourcing, Axon, Eureka, Config Server et outils MCP sont conservés.
Les crédits, notifications Kafka, Keycloak, Telegram et Angular complètent cette base.
Aucune opération ne débite un compte bancaire réel.

- [Architecture actualisée et parcours Telegram](docs/architecture.md)
- [Captures de la partie complémentaire](#captures-de-la-partie-complémentaire)
- [Sécurité et limites du déploiement local](SECURITY.md)

## Technologies et modules

Java 17, Maven, Spring Boot 3.5.16, Spring Cloud 2025.0.3, Axon 4.12.3,
Spring AI 1.1.2, PostgreSQL 17, Kafka 3.9.1, Keycloak 26.4.7,
Angular 22, Keycloak JS et Playwright. Toute la configuration Spring est en
`application.properties` et dans `config-repo/*.properties`.

| Module | Port local | Fonction |
|---|---:|---|
| config-service | 8888 | Configuration centralisée native |
| discovery-service | 8761 | Registre Eureka |
| gateway-service | 8080 | Routage et contrôle JWT/rôles |
| beneficiary-service | 8081 | Agrégat Axon, bénéficiaires, MCP de lecture |
| transfer-service | 8082 | Agrégat Axon, virements, MCP de lecture |
| chat-bot-service | 8083 | Chat web facultatif, liaison Telegram, automate et client MCP |
| credit-service | 8084 | Crédit Axon, décisions, projection et outbox Kafka, outils MCP |
| notification-service | 8085 | Consommateur durable et notifications par client |
| banking-common | — | Validation JWT, clés MCP et contrat des événements |
| angular-frontend | 4200 / 18080 | Interface principale client et conseiller |

L'interface React historique reste dans `frontend/` ; les fonctionnalités métier
ont aussi été reprises dans Angular. Angular est l'interface configurée dans le
déploiement complet et prend en charge l'authentification.

## Démarrage local

Prérequis : Docker avec Compose, JDK 17, Maven, Python 3, OpenSSL et Node 24.
Prévoir plusieurs minutes au premier démarrage et suffisamment de mémoire pour
les huit applications Java, Axon, Kafka et Keycloak. Ne lancez pas les modes local
et Compose complet simultanément : ils partagent notamment le port Keycloak.

```bash
git clone https://github.com/Barou-Charaf/Barou-Charaf-examen-sd-enset.git ebank
cd ebank
python3 scripts/init-local-env.py
# Configurer les variables facultatives Telegram/OpenAI dans le .env créé.
mvn -B verify
python3 scripts/run-local-stack.py --no-build
```

Dans un second terminal :

```bash
cd ebank/angular-frontend
npm ci
npm start
```

Ouvrir [Angular](http://localhost:4200). Attendre **Pile démarrée** dans le terminal
Java. Les journaux sont dans `.local-run/<service>.log`. `Ctrl+C` dans ce terminal
arrête ses processus Java et conserve les conteneurs et données. Une connexion
refusée avant la fin du démarrage signifie que le service n'écoute pas encore.

Le lanceur initialise les conteneurs avec `infrastructure/compose.yml`, les
identifiants, les clés de signature MCP et l'accès Axon applicatif. Chaque nouveau
service possède sa base : crédits `15434`, notifications `15435`, chatbot `15436`.
Les anciennes bases restent sur `15432` et `15433`. Axon utilise `18124`/`18024`,
Kafka `19092`, Keycloak `8180`. Les ports Docker locaux sont liés à `127.0.0.1`.

## Déploiement complet Docker

```bash
./scripts/deploy-local.sh
# Après une compilation/construction déjà effectuée :
./scripts/deploy-local.sh --no-build
```

Ouvrir [l'application déployée](http://localhost:18080).
Le script compile, construit les images, initialise l'infrastructure et exécute
les scénarios de démonstration. Les bases du mode complet utilisent un projet
Compose et des volumes distincts du mode local. Les services métier et bases
restent sur le réseau Docker ; seul le frontend et Keycloak sont exposés.

```bash
# État, journaux ou arrêt sans effacer les données
 docker compose --env-file .env -f compose.yml ps
 docker compose --env-file .env -f compose.yml logs --tail=80 credit-service
 docker compose --env-file .env -f compose.yml down
```

N'utilisez pas `down --volumes` si vous souhaitez conserver vos données.

## Comptes de démonstration

Le script d'initialisation crée ces comptes **locaux** à la première importation :

| Identifiant | Mot de passe par défaut | Rôle |
|---|---|---|
| client1 | client-demo | CLIENT |
| client2 | client2-demo | CLIENT |
| advisor | advisor-demo | ADVISOR |

Les mots de passe peuvent être définis dans `.env` avant la première importation.
Modifier `.env` après la création du realm ne change pas le mot de passe d'un
utilisateur existant : utiliser alors l'administration Keycloak.
[Keycloak](http://localhost:8180) utilise `admin` et la valeur locale
`KEYCLOAK_ADMIN_PASSWORD`. Angular utilise Authorization Code + PKCE ;
`ebank-demo-cli` autorise le password grant uniquement pour les tests locaux.

## Configuration et secrets

Le fichier [`.env-example`](.env-example) décrit les variables nécessaires, sans
secret réel. `python3 scripts/init-local-env.py` crée `.env` à partir de ce modèle
s'il n'existe pas, puis génère les secrets d'infrastructure manquants. Il conserve
les valeurs déjà renseignées et, sur une installation existante, réutilise celles
de l'ancienne infrastructure.

Le script génère aussi les clés RSA dans `.local-secrets/` et l'import Keycloak
dans `.local-run/keycloak/`. Avant cette génération, il inscrit les exclusions
locales dans `.git/info/exclude` pour protéger `.env`, les clés et les fichiers
d'exécution. Le modèle `.env-example` reste versionné. Les valeurs privées sont à
renseigner uniquement dans `.env` ; elles ne doivent jamais être publiées.

| Variable | Usage |
|---|---|
| DB_PASSWORD | Bases PostgreSQL de développement |
| KEYCLOAK_ADMIN_PASSWORD | Administration locale Keycloak |
| DEMO_CLIENT_PASSWORD / DEMO_CLIENT2_PASSWORD / DEMO_ADVISOR_PASSWORD | Comptes lors de la première importation |
| KEYCLOAK_PUBLIC_URL | URL navigateur et issuer, défaut `http://localhost:8180` |
| AXON_TOKEN / AXON_ADMIN_TOKEN | Accès applicatif / initialisation administrative Axon |
| KAFKA_PASSWORD | Authentification SASL/PLAIN du broker et des applications |
| TELEGRAM_BOT_ENABLED | `true` pour activer le long polling |
| TELEGRAM_BOT_TOKEN / TELEGRAM_BOT_USERNAME | Identifiants du bot (username sans `@`) |
| OPEN_AI_API | Clé OpenAI pour le chat web facultatif ; laisser vide pour le désactiver |
| OPENAI_API_KEY | Nom alternatif compatible, prioritaire s'il n'est pas vide |
| OPENAI_MODEL | Modèle du chat web, défaut `gpt-4o-mini` |

Pour Telegram, créer un bot avec BotFather, renseigner `TELEGRAM_BOT_TOKEN` et
`TELEGRAM_BOT_USERNAME`, puis passer `TELEGRAM_BOT_ENABLED` à `true`. Telegram
fonctionne sans clé OpenAI. Redémarrer le chatbot après une modification de ces
variables. Aucun secret n'est nécessaire dans le code source ou dans Angular.

Les paramètres de connexion (`DB_URL`, `DB_USERNAME`, `CONFIG_SERVER_URL`,
`EUREKA_URL`, `KEYCLOAK_ISSUER`, `KEYCLOAK_JWKS_URI`, `KAFKA_BOOTSTRAP_SERVERS`,
`MCP_PUBLIC_KEY_FILE`, `MCP_PRIVATE_KEY_FILE`, `CREDIT_MCP_URL`) sont injectés par
les lanceurs. Pour une autre adresse navigateur, adapter aussi les redirect URIs
et web origins du client Keycloak et `angular-frontend/public/config.json`.

## Crédits, notifications et conseiller

1. Se connecter avec `client1`, ouvrir **Mes crédits** et demander un montant
   positif (deux décimales maximum) sur **1 à 360 mois**.
2. Une référence `CR-…` est retournée. La demande est `PENDING`, avec date de
   soumission et propriétaire déduit du JWT. `Idempotency-Key` évite la création
   de doublons lors d'une répétition réseau.
3. Se connecter avec `advisor`, ouvrir **Espace conseiller**, filtrer par période
   de soumission et statut, puis **Examiner**. Accepter ou refuser avec un motif.
4. Le statut `ACCEPTED` ou `REJECTED` est définitif ; le conseiller et la date de
   décision sont enregistrés. Le tableau présente les compteurs et le délai moyen
   de décision des dossiers décidés sur la période (UTC).
5. Revenir avec `client1` : décision et notification apparaissent. `client2` ne
   voit ni cette demande ni sa notification. Le marquage comme lu vérifie aussi
   le propriétaire.

Événements : `credit.created.v1` et `credit.decision.v1`, clé Kafka = référence,
`eventId` UUID stable à chaque republication. Projection et outbox sont validées
ensemble ; l'outbox attend l'acquittement Kafka. La notification est persistée
avant l'acquittement du consommateur. La reprise est garantie tant que les
événements sont conservés dans Kafka (rétention locale : 7 jours).

Le service de crédit crée explicitement les topics avec trois partitions. La
création automatique par le broker et les consommateurs est désactivée pour
éviter une création concurrente avec un nombre de partitions différent lors du
premier démarrage. En Compose, le service de notifications démarre après le
service de crédit.

## Telegram et MCP

1. Renseigner les trois variables Telegram dans `.env`, puis redémarrer le chatbot.
2. Dans Angular, connecté comme client, choisir **Lier mon compte Telegram**.
3. Ouvrir le lien et appuyer sur **Start** dans la conversation privée. Le jeton
   aléatoire est stocké haché, expire après 5 minutes et ne s'utilise qu'une fois.
4. Envoyer `/credit`, un montant, puis une durée en mois. Le bot affiche le
   récapitulatif. **Seul le bouton Confirmer la demande crée le crédit**.
5. `/annuler` ou `/cancel` abandonne le parcours ; `/credit` redémarre une nouvelle
   conversation. Une conversation expire après 10 minutes ; un redémarrage du bot
   invalide les anciennes confirmations. Une dissociation invalide aussi l'ancien
   lien et son parcours. `/suivi` (ou `/track`) consulte uniquement ses demandes.

L'outil `submit_credit` reçoit seulement `amount` et `durationMonths` ; l'identité,
le nonce et les paramètres autorisés viennent d'une capacité RSA signée côté
serveur. `track_credits` n'accepte aucun identifiant de client. Les JWT Keycloak
ordinaires ne sont pas des jetons MCP. Une erreur réseau après confirmation donne
un résultat incertain : consulter `/suivi` avant de recommencer ; aucun renvoi
automatique de création n'est effectué. Les messages Telegram sont traités une
seule fois par `update_id`. Un seul poller doit utiliser un même token de bot.

Le chat web conserve ses quatre outils de lecture et ne reçoit pas l'outil de
création de crédits. Telegram fonctionne sans OpenAI. Ne pas configurer de webhook
Telegram pour ce mode de développement en long polling.

## Captures de la partie complémentaire

Les captures suivantes illustrent le parcours avec les comptes de démonstration :
authentification, dépôt, consultation, décision, notification et suivi Telegram.
Les montants, références et identités affichés sont des données de démonstration.

### 1. Authentification Keycloak

Angular redirige vers Keycloak pour la connexion. Les droits CLIENT et ADVISOR
déterminent ensuite les écrans accessibles et sont vérifiés par les API.

![Page de connexion Keycloak du realm E-Bank](docs/screenshots/suite/01-keycloak.png)

### 2. Dépôt d’une demande depuis Angular

Le client saisit le montant en MAD et la durée en mois. Le bouton **Soumettre ma
demande** déclenche le dépôt ; le service retourne ensuite une référence unique.
Cette capture montre une demande préparée de 25 000 MAD sur 24 mois.

![Formulaire Angular de demande de crédit](docs/screenshots/suite/02-demande-angular.png)

### 3. Consultation des demandes du client

L’espace client affiche les références, les montants, les durées, les statuts et
les décisions. Les dépôts Angular et Telegram alimentent cette même liste.

![Demandes enregistrées dans l’espace client](docs/screenshots/suite/03-demandes-client.png)

### 4. Notifications de décision

Les décisions reçues via Kafka sont persistées par le service de notifications.
Le client consulte le motif et peut marquer une notification comme lue.

![Notifications d’acceptation et de refus dans Angular](docs/screenshots/suite/04-notifications.png)

### 5. Liaison du compte Telegram depuis Angular

La liaison commence dans l’espace client authentifié. Un lien personnel à usage
unique permet ensuite d’associer l’identité Telegram au compte E-Bank ; il expire
après cinq minutes. La capture montre l’état **Compte Telegram lié**, après
l’association réussie.

![Section Angular de liaison du compte Telegram](docs/screenshots/suite/05-liaison-telegram.png)

### 6. Tableau de bord du conseiller

Les indicateurs regroupent les demandes des deux canaux : dossiers en attente,
acceptés, refusés et délai moyen de décision. Les filtres portent sur la période
de dépôt et le statut des dossiers.

![Tableau de bord conseiller avec indicateurs et filtres](docs/screenshots/suite/06-tableau-conseiller.png)

### 7. Décision motivée

Le conseiller choisit l’acceptation ou le refus et renseigne un motif obligatoire.
La capture montre la fenêtre de préparation ; **Confirmer la décision** enregistre
la décision définitive et déclenche la publication de son événement Kafka.

![Fenêtre de décision du conseiller avec motif](docs/screenshots/suite/07-decision-conseiller.png)

### 8. Telegram avant la liaison du compte

Avant l’association à une identité E-Bank, le bot invite l’utilisateur à lier son
compte depuis l’espace bancaire authentifié.

![Bot Telegram demandant la liaison préalable du compte](docs/screenshots/suite/08-telegram-avant-liaison.png)

### 9. Telegram : liaison réussie, annulation et suivi

Cette conversation montre le message **Compte lié**, le
début d’un parcours `/credit`, puis `/annuler` avant confirmation. Le bot répond
**Demande abandonnée. Aucun crédit créé.** La commande `/suivi` affiche ensuite
les demandes existantes du client avec leurs références et statuts ACCEPTED,
REJECTED et PENDING. L’absence de nouvelle demande après annulation est également
à contrôler dans Angular ; la capture illustre la réponse du bot.

![Conversation Telegram montrant la liaison, l’annulation et le suivi des demandes](docs/screenshots/suite/09-telegram-annulation-suivi.png)

### 10. Telegram : récapitulatif, confirmation et référence

Le client renseigne **1 200 MAD sur 12 mois**. Le bot affiche le récapitulatif et
le bouton **Confirmer la demande**, puis annonce l’enregistrement avec la référence
`CR-1e3573ca-5376-3ba1-8518-144f1983a685`. Le `/suivi` suivant retrouve cette demande
au statut **PENDING**. Cette même référence figure dans les captures Angular des
demandes client et du tableau conseiller ci-dessus.

![Dépôt Telegram de 1 200 MAD sur 12 mois avec récapitulatif, confirmation, référence et suivi PENDING](docs/screenshots/suite/10-telegram-depot-confirmation.png)

### 11. Telegram : suivi après acceptation du conseiller

La conversation montre la demande
`CR-1e3573ca-5376-3ba1-8518-144f1983a685`, de **1 200 MAD sur 12 mois**, d’abord
**PENDING**, puis **ACCEPTED** dans la réponse au `/suivi` suivant. La référence
reste identique à celle du dépôt Telegram et des écrans Angular : cette dernière
capture illustre le suivi de la demande après son traitement par le conseiller.

![Suivi Telegram de la même demande passant de PENDING à ACCEPTED](docs/screenshots/suite/11-telegram-suivi-accepte.png)

Pour reproduire ce parcours, utiliser le même compte client pour les dépôts Angular
et Telegram, puis retrouver la référence Telegram dans l'espace conseiller.
Les contrôles d’accès, la déduplication et la reprise Kafka sont couverts par les
scénarios de test décrits ci-dessous.

## API et Swagger

En mode local :

- [Bénéficiaires](http://localhost:8081/swagger-ui/index.html)
- [Virements](http://localhost:8082/swagger-ui/index.html)
- [Chat et liaison Telegram](http://localhost:8083/swagger-ui/index.html)
- [Crédits et décisions](http://localhost:8084/swagger-ui/index.html)
- [Notifications](http://localhost:8085/swagger-ui/index.html)

Utiliser **Authorize** avec Keycloak avant les endpoints protégés. Un client reçoit
`403` sur l'espace conseiller ; une ressource appartenant à un autre client retourne
`404`. Les spécifications et la santé restent publiques, les endpoints métier
vérifient leur propre JWT même lorsqu'on contourne la Gateway.

Principaux endpoints : `POST/GET /api/credits`, `GET /api/credits/{reference}`,
`GET /api/advisor/credits?from=…&to=…&status=…`,
`PATCH /api/advisor/credits/{reference}/decision`, `GET /api/notifications`,
`PATCH /api/notifications/{eventId}/read`, `POST /api/telegram/link-token`,
`GET/DELETE /api/telegram`. Le transport MCP crédit est `POST /mcp/credit` sur le
réseau interne, sans route publique dans la Gateway.

## Vérifications

```bash
mvn -B verify
npm --prefix angular-frontend ci
npm --prefix angular-frontend run build
# Pile locale démarrée : crée des données de démonstration identifiées
python3 scripts/demo-scenarios.py
# Capacités MCP signées, contre le vrai service crédit local :
python3 scripts/demo-mcp.py
# Vérification Telegram sans envoyer de message :
python3 scripts/check-telegram.py
# Angular et Keycloak démarrés :
npm --prefix angular-frontend test
```

Les tests Java vérifient CQRS/ES, l'authentification et les rôles, l'isolation des
clients, les décisions définitives, les capacités MCP, l'idempotence de création,
l'outbox en cas de panne broker, les liens Telegram expirés/réutilisés et les
conversations annulées/interrompues. Un broker Kafka embarqué teste les doublons
et la récupération des événements produits pendant l'arrêt du consommateur.
Les tests n'appellent ni Telegram ni OpenAI. Le script de démonstration vérifie
les vrais JWT Keycloak, la Gateway, les bases, Axon et Kafka ; il préserve également
les parcours bénéficiaire/virement et la découverte des quatre outils MCP.

Pour démontrer une panne consommateur en Docker : arrêter `notification-service`,
prendre une nouvelle décision dans Angular, puis redémarrer ce service. La
notification doit apparaître une seule fois. Les volumes doivent être conservés.
