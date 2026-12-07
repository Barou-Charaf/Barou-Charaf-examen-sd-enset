# Interface React — Atlas

Interface française de démonstration pour le POC ENSET. React et Vite sont utilisés
dans une application cliente, sans dépendance à un service d'hébergement externe.
Références : [React](https://react.dev/learn/build-a-react-app-from-scratch) et
[Vite](https://vite.dev/guide/).

## Démarrage local

Prérequis : Node.js 22.12+ (vérifié avec Node 24) et npm. Démarrer le backend
depuis la racine avec `python3 scripts/run-local-stack.py --no-build` si les JAR
existent déjà. Attendre `Pile démarrée`. Dans un autre terminal :

```bash
cd /home/cber/Desktop/examinSd/frontend
npm ci
npm run dev
```

Ouvrir http://localhost:5173 et garder ce terminal ouvert. Ctrl+C arrête Vite.
Les routes `#overview`, `#beneficiaries`, `#transfers` et `#chat` permettent aussi
d'ouvrir directement une vue ou de naviguer avec les boutons du navigateur.

Le navigateur appelle uniquement `/api` sur son origine. Le proxy Vite transmet
ces appels à `http://127.0.0.1:8080` (Gateway). Il n'y a pas d'appels directs
aux ports 8081–8083 depuis l'interface, ni de modification CORS du backend.
Le port 5173 est strict : si une instance existe déjà, utiliser cette instance
ou l'arrêter, au lieu de démarrer silencieusement sur un autre port.

## Parcours disponibles

- Tableau de bord : compteurs réels, derniers virements et accès à l'assistant.
- Bénéficiaires : liste, recherche, détail et création. RIB de 24 chiffres,
  conservé comme texte pour ne pas perdre les zéros initiaux.
- Virements : création, recherche, filtre de statut et détail complet. Un
  bénéficiaire existant est obligatoire. Le montant est supérieur à 100 DH,
  avec deux décimales au maximum, dans la limite du solde simulé de 10 000 DH.
- Un virement en attente peut être exécuté, rejeté ou annulé après confirmation.
  Les états définitifs n'offrent aucune nouvelle transition.
- Assistant : état de configuration, suggestions, questions et réponses.
  L'historique visuel reste dans l'onglet ; chaque requête envoyée au serveur
  ne contient que la nouvelle question. Aucun historique n'est conservé après
  rechargement de la page. Les réponses sont rendues en texte, sans HTML.

Après une écriture acceptée, l'interface attend la projection pendant environ
dix secondes. En cas de retard, elle affiche la confirmation avec l'identifiant
et propose une actualisation manuelle ; elle ne renvoie pas la commande.
En cas de perte de connexion pendant une écriture, vérifier la liste avant de
réessayer. Le backend reste l'autorité pour les règles métier et les transitions.
Une lecture en erreur conserve éventuellement les anciennes données avec un
avertissement explicite. Les boutons d'actualisation permettent de réessayer.

Le bouton d'envoi du chatbot nécessite une clé configurée côté serveur et quatre
outils MCP. Ce statut ne garantit pas la validité de la clé ni le quota OpenAI.
Consulter [le guide du chatbot](../chat-bot-service/README.md) si nécessaire.
Ne placer **aucune clé** dans le frontend, une variable `VITE_*` ou le navigateur.
Les questions et les résultats utiles sont transmis à OpenAI par le chatbot.

## Vérification

```bash
npm run build
npm test
```

Les tests utilisent Chrome en mode headless, installé sur la machine. Si Chrome
est absent : `npx playwright install chrome`. Les sept tests isolés simulent les
réponses HTTP et couvrent création, validation, transitions, erreurs métier,
clé absente, affichage texte, indisponibilité, retard de projection et mobile.
Ils ne nécessitent aucune clé OpenAI et n'appellent pas le fournisseur réel.

Le parcours réel est séparé et **crée un bénéficiaire et un virement de 150 DH,
puis exécute ce virement** dans les bases locales :

```bash
LIVE_API=1 npm test -- tests/live.spec.js
```

Il passe par le navigateur, le proxy Vite et la Gateway. Il vérifie aussi
l'absence d'erreurs JavaScript et de débordement horizontal sur mobile.
Il n'envoie pas de question à OpenAI. Les résultats, traces d'échec et aperçus
visuels sont dans `../.local-run/`, ignoré par Git.

Pour examiner le build compilé :

```bash
npm run build
npm run preview
```

Prévisualisation sur http://localhost:4173, avec le même proxy vers la Gateway.
Vite preview est une vérification locale, pas le serveur de production. Le
contenu de `dist/` nécessite un serveur statique avec routage `/api` vers la
Gateway lors du déploiement, prévu à l'étape DevOps. Le frontend n'est pas un
microservice Spring Boot et ne constitue pas un module Maven.

L'authentification et les droits d'accès ne sont pas implémentés à cette étape.
Les soldes restent simulés ; aucun débit bancaire réel n'est effectué.
