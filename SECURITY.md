# Proposition de sécurité — POC bancaire ENSET

**Statut : conception pour la question 9 de l'examen, non implémentée.**
L'énoncé demande de proposer les mécanismes d'authentification, de contrôle des
accès et de protection des communications. Ce document décrit une cible adaptée
aux services existants ; il ne transforme pas le POC actuel en application sécurisée.

## 1. État constaté

Revue des sources et configurations réalisée le 7 décembre 2026 :

| Élément | Présent dans le POC | Limite constatée |
| --- | --- | --- |
| API REST | Validation des champs et règles métier | Pas de configuration Spring Security ni de contrôle d'identité |
| Propriété des données | UUID des bénéficiaires et virements | Pas de propriétaire dans les agrégats et projections |
| MCP | Quatre outils de lecture ; listes limitées à 50 | Lectures globales, sans filtrage par client ni authentification MCP |
| Réseau Compose complet | Seul Nginx publie un port sur 127.0.0.1 | HTTP interne, pas de TLS ni de politique d'accès interservices |
| Secrets | `.env` ignoré, clé OpenAI transmise seulement au chatbot | Variables accessibles aux administrateurs de l'hôte ; pas de coffre ni de rotation automatisée |
| Images et CI | JRE exécuté avec un utilisateur applicatif ; tests ; permission GitHub `contents: read` | Pas d'analyse de vulnérabilités, de signature d'images ou de scan de secrets dans le pipeline |

Les lectures sans jeton de `/api/beneficiaries`, `/api/transfers` et
`/api/chat/status` via la Gateway ont retourné **HTTP 200**. Les exclusions Git
du rapport, de `.gitignore` et du fichier de secrets ont été vérifiées.
Ces constats sont un audit ciblé, pas un audit de pénétration ni une preuve de
sécurité globale. Les ports de développement restent ceux des étapes précédentes.

## 2. Authentification proposée

**Choix de conception : Keycloak avec OpenID Connect et OAuth 2.0.** React
utiliserait un client public `banking-web`, sans secret dans le navigateur,
et le flux Authorization Code avec PKCE S256. Configurer les URI de redirection
et origines explicitement ; désactiver les flux implicite et mot de passe.
L'adaptateur OIDC gère `state`, `nonce` et le renouvellement des jetons.
Les jetons resteraient en mémoire, sans stockage dans `localStorage` ou une URL.
Prévoir une session limitée, des jetons d'accès courts et une authentification
multifacteur pour les opérateurs et administrateurs.
[Référence Keycloak](https://www.keycloak.org/securing-apps/javascript-adapter).

Flux cible : connexion React → Keycloak → jeton d'accès → Gateway → service métier.
La Gateway réactive utiliserait `SecurityWebFilterChain` ; les services MVC,
`SecurityFilterChain`, avec le support OAuth2 Resource Server de Spring Security.
Chaque destinataire vérifierait signature, algorithme autorisé, émetteur,
expiration, début de validité et audience `banking-api`. Ajouter explicitement
le contrôle d'audience : la seule configuration de l'émetteur ne suffit pas.
Utiliser un jeton d'accès, jamais l'ID token, pour appeler une API. Une validation
à la Gateway ne remplace pas celle du service destinataire.
[Référence réactive](https://docs.spring.io/spring-security/reference/6.5/reactive/oauth2/resource-server/jwt.html),
[référence MVC](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/jwt.html).

Définir des scopes distincts : `beneficiaries:read`, `beneficiaries:write`,
`transfers:read`, `transfers:create`, `transfers:cancel`, `transfers:process`
et `chat:read`. Mapper explicitement les rôles Keycloak aux autorités Spring ;
ce mapping n'est pas ajouté au POC par ce document. Refuser les accès non prévus.

## 3. Autorisation et isolation entre clients

Politique proposée, à confirmer avec les responsables métier :

| Action | CLIENT | AGENT bancaire | ADMIN technique | Chatbot délégué |
| --- | --- | --- | --- | --- |
| Lire bénéficiaires et virements | Ses données | Périmètre attribué | Aucun accès métier par défaut | Données du client authentifié uniquement |
| Créer un bénéficiaire ou un virement | Ses données et son compte source | Pas de droit implicite | Non | Non |
| Annuler un virement PENDING | Son virement | Périmètre attribué | Non | Non |
| Exécuter ou rejeter un PENDING | Non | Avec `transfers:process` | Non | Non |
| Administrer les identités et services | Non | Non | Oui, avec traçabilité | Non |

Les transitions métier PENDING → EXECUTED/REJECTED/CANCELED restent obligatoires,
même pour un opérateur autorisé. Le rôle ADMIN ne confère pas automatiquement
des droits financiers. Les contrôles serveur sont nécessaires même si React
masque les boutons interdits.

Ajouter un `ownerId` stable, dérivé du `sub` du jeton validé, aux agrégats,
événements et projections. Ne jamais accepter un propriétaire fourni par le
formulaire, un en-tête libre ou un argument généré par le modèle. Les listes,
détails, compteurs et outils MCP doivent appliquer le même filtre de propriété.
La requête Axon `beneficiary.exists` devra aussi tenir compte du propriétaire.
Vérifier séparément que le compte source appartient au client : le contrôle
actuel du format du RIB et le solde simulé ne prouvent pas cette propriété.

Un UUID difficile à deviner n'est pas une autorisation. Retourner 401 pour une
authentification absente/invalide, 403 pour un droit insuffisant, et une réponse
404 uniforme pour un objet absent ou appartenant à un autre client. Éviter les
fuites par les totaux et les recherches. Les données historiques sans propriétaire
doivent être rapprochées par une migration explicite ; refuser leur exposition
client tant que ce rapprochement n'est pas établi.
[Risque OWASP : autorisation par objet](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/).

## 4. Commandes, événements et communications

- Terminer HTTPS à Nginx avec un certificat valide ; activer TLS entre Nginx,
  Gateway et services. Ajouter une identité de service avec mTLS pour les
  échanges internes, sans remplacer les contrôles métier par le seul certificat.
- Séparer réseaux d'entrée, applicatifs et données ; autoriser uniquement les
  flux nécessaires. Ne pas publier PostgreSQL, Axon, Config Server et Eureka
  sur Internet. Protéger leurs interfaces d'administration par des accès dédiés.
- Activer TLS sur les connexions HTTP/gRPC d'Axon et son contrôle d'accès avec
  des identités applicatives non administratrices. Adapter les permissions aux
  possibilités de la version 2025.2 et de la licence retenue ; ne pas supposer
  qu'une intégration OAuth2 Axon est incluse. Les jetons Axon identifient les
  applications, pas les propriétaires des données bancaires.
- Contrôler les droits avant l'envoi d'une commande et à sa réception. Pour les
  échanges asynchrones, prévoir un contexte d'autorisation interne signé,
  court et lié à l'opération : sujet, droits, ressource, audience et identifiant
  de requête. Vérifier l'émetteur, l'intégrité et la validité dans les handlers.
  Un simple `ownerId` dans les métadonnées Axon n'est pas une preuve d'identité.
- Prévoir une clé d'idempotence liée au client et au contenu de la commande pour
  éviter une double création lors d'une nouvelle tentative. Conserver les règles
  de concurrence et de transition au niveau de l'agrégat.
- Enregistrer dans les événements les données de propriété nécessaires au replay
  et les identifiants d'audit, sans jeton Bearer ni secret. Écarter aussi les
  justificatifs d'autorisation des métadonnées persistées. Le replay reconstruit
  les projections ; il ne dépend pas d'une session utilisateur encore valide.
- Utiliser TLS avec validation du certificat PostgreSQL, des comptes applicatifs
  non superutilisateurs et un compte de migration séparé pour le DDL. Le chatbot
  ne reçoit aucun accès direct à la base. Une source de données MCP dédiée en
  lecture seule peut compléter le filtrage applicatif.

[Sécurité Axon](https://docs.axoniq.io/axon-server-reference/v2026.0/axon-server/security/),
[TLS Axon](https://docs.axoniq.io/axon-server-reference/v2025.1/axon-server/security/ssl/).

## 5. Protection du chatbot et de MCP

Authentifier `/api/chat` et les endpoints `/mcp`. Le rôle technique du chatbot
ne doit pas lui permettre de lire toutes les données. Prévoir un échange de
jeton délégué conservant le sujet du client, avec audience propre à chaque
serveur MCP (`beneficiaries-mcp` ou `transfers-mcp`) et scopes de lecture réduits.
Un jeton destiné à `banking-api` ne serait pas accepté tel quel par MCP.
Configurer et tester cet échange avec les versions retenues ; le client Spring
AI 1.1.2 actuel ne met pas en œuvre cette délégation.

Les serveurs MCP déduiraient le propriétaire du jeton validé, jamais des arguments
de l'outil. L'en-tête d'autorisation doit être associé à chaque invocation ; ne
pas modifier un jeton global partagé entre utilisateurs. Tester explicitement
deux conversations concurrentes pour prévenir les mélanges d'identité.
[Référence MCP](https://modelcontextprotocol.io/specification/latest/basic/security_best_practices).

Conserver les quatre outils de lecture et une liste d'endpoints autorisés.
Les descriptions et résultats d'outils restent des données non fiables ; le
modèle ne décide jamais des droits. Une consigne système ne remplace pas un
contrôle serveur. Limiter fréquence, durée, nombre d'appels d'outils et budget
de génération par utilisateur ; interrompre les boucles répétées.

Créer des réponses MCP minimales : masquer les RIB sauf leurs derniers chiffres,
limiter les identifiants et supprimer les données personnelles inutiles avant
leur transmission au fournisseur du modèle. Informer l'utilisateur du traitement
externe et n'autoriser que les données nécessaires selon la politique retenue.
Ne jamais transmettre clés, jetons ou secrets de configuration au modèle.

## 6. Secrets, navigateur, exploitation et CI

Remplacer les secrets de production en variables d'environnement par un coffre
ou des fichiers montés à accès restreint, avec adaptation du chargement Spring.
Ne pas supposer que les variables `*_FILE` sont comprises automatiquement.
Séparer les secrets par service et environnement ; remplacer toute clé exposée,
prévoir rotation et révocation, et ne pas publier les configurations résolues.

Ajouter une CSP adaptée au build React et à l'IdP, `nosniff`, une politique de
référent restrictive et HSTS après validation HTTPS. Garder une origine unique
pour le frontend et les API ; définir strictement CORS si d'autres origines sont
nécessaires. Pour les API exclusivement Bearer sans cookie d'authentification,
évaluer explicitement la politique CSRF ; toute introduction ultérieure de
sessions/cookies exige une protection CSRF adaptée. Réserver Swagger et les
endpoints d'administration aux environnements ou rôles autorisés ; ne publier
qu'une santé minimale sans détail sensible.

Journaliser acteur, opération, identifiant de ressource, résultat et corrélation,
sans RIB complet, jeton, clé ou conversation intégrale. Centraliser les journaux
avec contrôle d'accès et durée de conservation définie. Chiffrer les volumes et
sauvegardes, tester la restauration et définir la conservation des données
personnelles dans l'Event Store ; éviter leur duplication inutile dans les événements.

Ajouter au pipeline un scan de secrets, une analyse des dépendances et images,
une nomenclature logicielle et des contrôles bloquants adaptés aux risques.
Figer les actions GitHub par SHA et les images de livraison par digest, avec
une procédure de mise à jour. Séparer le déploiement de production du runner CI
éphémère ; utiliser une identité de déploiement limitée et une approbation dédiée.

## 7. Plan de validation futur — non exécuté

| Scénario à automatiser | Résultat attendu après implémentation |
| --- | --- |
| Jeton absent, expiré, falsifié, mauvais émetteur ou mauvaise audience | HTTP 401 à la Gateway et au service direct |
| CLIENT tentant une exécution réservée à AGENT | HTTP 403, aucun événement d'exécution |
| Client A lisant/modifiant une ressource de B par REST, QueryBus ou MCP | Refus uniforme ; aucune donnée, aucun total de B |
| Création avec compte source ou bénéficiaire d'un autre client | Refus côté métier, même si la requête HTTP semble valide |
| MCP avec jeton destiné à l'API REST ou scope d'écriture | Refus ; aucun outil d'écriture disponible |
| Conversations simultanées A/B et instruction malveillante dans une description | Identités isolées ; aucune donnée hors périmètre |
| Nouvelle tentative de la même commande | Un seul effet métier pour la clé d'idempotence |
| Faux contexte Axon, certificat non valide ou identité de service inconnue | Refus avant traitement métier |
| Replay de l'Event Store après migration de propriété | Propriétaires et filtres conservés, aucun besoin d'ancien jeton |
| Analyse des logs, images et artefacts | Absence de secrets et de données bancaires inutiles |

Ordre d'implémentation recommandé : propriété et migration des données ; IdP et
validation JWT ; autorisation REST/Axon ; délégation MCP ; TLS et secrets ;
tests adversariaux et contrôles CI. Les API actuelles restent celles du POC.
