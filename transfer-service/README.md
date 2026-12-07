# Service virements

Depuis l’étape 5, Config Server et Eureka doivent être démarrés avant ce service.
Le lancement recommandé de toute la pile est `python3 scripts/run-local-stack.py`
depuis la racine ; voir le [guide global](../README.md). Le lanceur propre au module
reste utilisable lorsque les services techniques sont déjà actifs.

## Démarrage

Démarrer le service bénéficiaires à jour puis, depuis la racine :

```bash
./transfer-service/scripts/run-docker.sh
```

Le lanceur démarre l'infrastructure Compose et utilise la base PostgreSQL
`transfers` sur le port 15433 (utilisateur `transfers`). Elle dispose de son propre
volume et ne partage aucune table avec les bénéficiaires. Le secret de développement
vient de `infrastructure/.env`, ignoré par Git. Axon Server est commun, port 18124.
Le service HTTP écoute sur 8082. Le lanceur nécessite Docker Compose, Java 17,
Maven et Python 3. Pour un autre environnement, exporter DB_URL, DB_USERNAME,
DB_PASSWORD et AXON_SERVERS puis lancer `mvn spring-boot:run` dans ce module.

## Contrat et règles

- POST `/api/transfers` : beneficiaryId (UUID), sourceRib (24 chiffres), amount,
  description (1 à 500 caractères), type (`NORMAL` ou `INSTANT`). Le serveur fixe
  l'identifiant et la date UTC ; état initial `PENDING`. Réponse 201 + Location.
- GET `/api/transfers` et GET `/api/transfers/{id}` : projections asynchrones.
- PATCH `/api/transfers/{id}/status` avec `{"status":"EXECUTED"}` : 204 après commande.
- Seules transitions : PENDING vers EXECUTED, REJECTED ou CANCELED. Toute autre
  transition, même vers le même état, renvoie 409. Un identifiant absent renvoie 404.
- Montant strictement supérieur à 100 DH ; deux décimales au plus. Solde simulé
  fixe de 10 000 DH, ou zéro pour le RIB constitué de 24 zéros. Aucun débit ou
  réservation réelle ; plusieurs virements ne diminuent pas ce solde simulé.
- Une méthode privée de l'agrégat simule la vérification du solde.
- Vérification du bénéficiaire via Query Bus Axon : requête nommée
  `beneficiary.exists`, payload UUID, résultat Boolean. Pas de dépendance Java
  entre les microservices. Le service bénéficiaires doit être actif et sa
  projection à jour. Une absence donne 400, une indisponibilité donne 503.
- Les deux types de virement suivent les mêmes règles dans le POC.
- Une création refusée ne produit pas d'événement. REJECTED est un état ultérieur.
- Les projections peuvent être brièvement en retard. Après un timeout, vérifier
  le résultat avant de réessayer : les POST ne sont pas idempotents.
- Les erreurs métier utilisent des codes transmis à travers Axon Server.

## Vérification

```bash
mvn -pl transfer-service,beneficiary-service -am verify
```

Les fixtures testent les seuils, les transitions et les événements ; l'intégration
Spring utilise H2 et un Event Store JPA local, avec une vérification bénéficiaire
substituée. Le test réel avec les deux services et Axon Server complète ces tests.
