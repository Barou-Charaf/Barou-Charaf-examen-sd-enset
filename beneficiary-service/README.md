# Service bénéficiaires

Depuis l’étape 5, Config Server et Eureka doivent être démarrés avant ce service.
Le lancement recommandé de toute la pile est `python3 scripts/run-local-stack.py`
depuis la racine ; voir le [guide global](../README.md). Le lanceur propre au module
reste utilisable lorsque les services techniques sont déjà actifs.

Java 17, Spring Boot 3.5, Axon 4.12.3. Les événements sont conservés dans Axon Server ; PostgreSQL contient la projection et les tokens du processeur d'événements. Les agrégats sont reconstruits à partir des événements. La projection est asynchrone : après un POST réussi, un GET peut temporairement retourner 404.

## Démarrage recommandé : infrastructure Docker isolée

Depuis la racine du dépôt :

```bash
./beneficiary-service/scripts/run-docker.sh
```

Depuis le dossier `beneficiary-service` : `./scripts/run-docker.sh`.
Le script crée une fois `infrastructure/.env` avec un mot de passe aléatoire
et des permissions restrictives, puis démarre PostgreSQL et Axon Server.
Il attend leur disponibilité, exporte les paramètres correspondants et lance
le service avec Maven. Docker, Docker Compose, Java 17, Maven, Python 3 et `psql`
sont requis. Le fichier `.env` est ignoré par Git et ne doit pas être publié.

PostgreSQL utilise le port local 15432, Axon gRPC le port 18124, son interface
le port 18024 et l'application le port 8081. Le port gRPC annoncé par Axon
correspond au port exposé pour permettre sa reconnexion depuis l'hôte.
L'infrastructure est réservée au développement local, sans authentification Axon.

Les volumes conservent les données entre les redémarrages. Conserver aussi
`infrastructure/.env` : changer ce fichier ne change pas le mot de passe d'une
base déjà initialisée. Ne pas supprimer les volumes pour corriger un mot de passe.
Les variables `DB_*` exportées dans un autre terminal ne sont pas nécessaires
avec ce lanceur, qui utilise les paramètres de cette infrastructure dédiée.

Démarrer seulement l'infrastructure :

```bash
./beneficiary-service/scripts/run-docker.sh --infra-only
```

Arrêter l'infrastructure sans effacer les données, depuis la racine :

```bash
docker compose --env-file infrastructure/.env -f infrastructure/compose.yml stop
```

## Démarrer en développement

Préparer Axon Server (gRPC 8124) et une base PostgreSQL `beneficiaries`. Les paramètres sont `AXON_SERVERS`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. Aucun mot de passe n'est fourni par défaut. `ddl-auto: update` est réservé au POC ; des migrations seront nécessaires hors développement.

Depuis la racine :

```bash
mvn -pl beneficiary-service -am verify
export DB_URL=jdbc:postgresql://localhost:5432/beneficiaries
export DB_USERNAME=beneficiaries
read -rs -p 'Mot de passe PostgreSQL : ' DB_PASSWORD
export DB_PASSWORD
java -jar beneficiary-service/target/beneficiary-service-0.0.1-SNAPSHOT.jar
```

## Démarrage avec vérification des prérequis

Depuis le dossier `beneficiary-service` :

```bash
./scripts/run-local.sh
```

Le script demande le mot de passe PostgreSQL si `DB_PASSWORD` n'est pas exportée,
vérifie une connexion SQL réelle puis l'accessibilité du port Axon avant de lancer
`mvn spring-boot:run`. Il ne stocke pas le mot de passe. Les variables du terminal
ne sont pas automatiquement conservées dans un nouveau terminal. Un fichier
`.env` seul n'est pas automatiquement chargé par Spring Boot.

Si PostgreSQL répond `password authentication failed for user "beneficiaries"`,
le serveur est joignable mais refuse les identifiants. Vérifier `DB_URL`,
`DB_USERNAME` et le mot de passe du rôle PostgreSQL. Ne pas ajouter un dialecte
Hibernate pour masquer cet échec : la connexion doit d'abord être rétablie.
Le lanceur ne crée ni rôle ni base et ne réinitialise aucun mot de passe existant.
Axon Server doit aussi être démarré ; les conteneurs de tests temporaires ne
constituent pas une infrastructure permanente.

## API

```bash
curl -i -X POST http://localhost:8081/api/beneficiaries \
  -H 'Content-Type: application/json' \
  -d '{"lastName":"Barou","firstName":"Charaf","rib":"123456789012345678901234","personType":"PHYSICAL"}'
curl http://localhost:8081/api/beneficiaries
```

- POST : 201 avec un identifiant UUID et un en-tête Location, après validation de la commande.
- GET `/api/beneficiaries` : liste des projections.
- GET `/api/beneficiaries/{id}` : projection ou 404.
- Noms non blancs, limités à 100 caractères ; type `PHYSICAL` ou `LEGAL`.
- Simulation privée du RIB : exactement 24 chiffres ASCII ; la valeur `000000000000000000000000` simule un refus. Ce n'est pas une validation de clé bancaire réelle.
- RIB invalide : 400. Indisponibilité du traitement : 503. Après un timeout, vérifier le résultat avant de réessayer : l'API n'assure pas l'idempotence des demandes POST.
- Aucune unicité du RIB, suppression, modification ou authentification n'est ajoutée à cette étape.

## Tests

Les fixtures Axon vérifient les décisions métier et les événements. Le test Spring utilise H2 et un Event Store JPA local, sans Axon Server, afin de vérifier le circuit commande / événement / projection / requête et les réponses HTTP. Il ne remplace pas une vérification avec Axon Server et PostgreSQL.
