# Service bénéficiaires

Java 17, Spring Boot 3.5, Axon 4.12.3. Les événements sont conservés dans Axon Server ; PostgreSQL contient la projection et les tokens du processeur d'événements. Les agrégats sont reconstruits à partir des événements. La projection est asynchrone : après un POST réussi, un GET peut temporairement retourner 404.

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
