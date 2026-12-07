# Étape 8 — Docker et intégration continue

## Deux environnements indépendants

- `infrastructure/compose.yml` conserve les bases et Axon utilisés par les
  applications Java locales (étapes précédentes).
- `compose.yml`, à la racine, décrit la pile complète de dix conteneurs : six
  applications Spring Boot, React servi par Nginx, Axon et deux PostgreSQL.
  Le projet `examinsd-compose` utilise ses propres volumes et son propre réseau.
  Il n'importe pas les données de `examinsd-local`.

Seul Nginx publie un port hôte : http://localhost:18080. Les appels `/api/`
passent de Nginx à la Gateway puis aux services découverts dans Eureka. Les
adresses internes utilisent les noms Docker. Axon annonce `axonserver:8124` ;
les deux serveurs MCP sont joints directement par le chatbot dans ce réseau.

Les dépendances attendent les contrôles de santé. Config Server démarre avant
Eureka ; son enregistrement auprès d'Eureka se rétablit lorsque celui-ci est prêt.
Les services métier démarrent avant le client MCP. Les paramètres non secrets
de `config-repo/` sont copiés dans les images Java.

## Compiler et déployer localement

Prérequis : Java 17, Maven, Node 22.12+ (24 utilisé en CI), npm, Python 3 et
Docker Compose avec `up --wait`. Prévoir suffisamment de mémoire pour dix
conteneurs ; éviter de doubler toute la pile Java sur une machine déjà chargée.

```bash
cd /home/cber/Desktop/examinSd
./scripts/deploy-local.sh
```

Le script crée `infrastructure/.env` avec des permissions 600 uniquement si ce
fichier est absent. Il conserve le mot de passe existant, compile les JAR,
construit le frontend, construit sept images, démarre la pile et vérifie ses
lectures HTTP. Il ne lance pas les tests unitaires ; ceux-ci font partie du CI.
Après construction des images, `./scripts/deploy-local.sh --no-build` les réutilise.

Les Dockerfiles empaquettent les artefacts déjà compilés : exécuter `mvn package`
et `npm --prefix frontend run build` avant un `docker compose build` manuel.
Cette séparation évite de compiler les six modules Maven six fois. Les listes
blanches `.dockerignore` excluent les sources inutiles, `.env`, Git et le rapport.
Le JRE s'exécute avec un utilisateur non privilégié. Aucune clé n'est incorporée
aux images ou à la configuration distante.

Le chatbot peut démarrer sans clé OpenAI : les quatre outils MCP et les API
métier restent testables. Si `OPENAI_API_KEY` existe dans l'environnement du
terminal, Compose la transmet uniquement au chatbot. Les scripts de contrôle
et le pipeline n'envoient aucune question à OpenAI.

Commandes utiles :

```bash
# Validation sans afficher les valeurs de secrets
docker compose --env-file infrastructure/.env -f compose.yml config --quiet
docker compose --env-file infrastructure/.env -f compose.yml ps
docker compose --env-file infrastructure/.env -f compose.yml logs --tail=50
python3 scripts/check-compose.py

# Optionnel : crée un bénéficiaire et un virement de test, puis l'exécute
python3 scripts/check-compose.py --exercise-api

# Arrêter cette pile en conservant ses données
docker compose --env-file infrastructure/.env -f compose.yml down
```

Ne pas ajouter `--volumes` à la dernière commande pour conserver les données.
Le port peut être changé avec `WEB_PORT`, et le tag d'image avec `IMAGE_TAG`.
En cas d'échec de `up --wait`, consulter `ps` et `logs` avant toute relance.

## Pipeline GitHub Actions

Le workflow `.github/workflows/ci.yml` s'exécute après un push, une pull request
ou un lancement manuel. Il n'effectue aucun commit ni publication d'image.

1. Installer Java 17 et Node 24 avec caches Maven/npm.
2. Exécuter `mvn verify` : tests puis création des six JAR.
3. Installer les dépendances et compiler React ; installer Chrome pour Playwright.
4. Exécuter les sept tests navigateur avec API simulées.
5. Générer un mot de passe de base éphémère et le masquer dans les journaux.
6. Valider Compose et construire les sept images taguées avec le SHA Git.
7. Déployer automatiquement la pile sur le runner et attendre sa santé.
8. Tester le frontend, les lectures via Gateway, les quatre outils disponibles,
   puis un parcours métier réel avec vérification des réponses 201/204/400/409.
9. Conserver les rapports et journaux pendant sept jours, puis supprimer les
   conteneurs et volumes de ce déploiement CI uniquement, même après un échec.

Le déploiement est un environnement de validation temporaire. Aucun serveur
de production, registre externe ou cluster Kubernetes n'est configuré. Le
workflow distant ne peut être validé qu'après le push effectué par l'utilisateur.
Les images de base utilisent des tags de distribution maintenus ; pour une
livraison de production reproductible, les figer par digest et gérer leur mise
à jour. La sécurisation globale est traitée à l'étape suivante.

Références : [ordre de démarrage Compose](https://docs.docker.com/compose/how-tos/startup-order/)
et [déclencheurs GitHub Actions](https://docs.github.com/en/actions/how-tos/write-workflows/choose-when-workflows-run/trigger-a-workflow).
