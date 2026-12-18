# Sécurité mise en œuvre

## Frontière utilisateur

Angular utilise Keycloak OpenID Connect, Authorization Code et PKCE S256. Le token
reste en mémoire et est renouvelé avant les appels. La Gateway et chaque service
valident séparément la signature, l'issuer, l'audience `banking-api` et l'expiration.
Les rôles sont issus de `realm_access.roles`, jamais d'un formulaire ou d'un header
choisi par le client. Le routage Angular est une aide d'interface ; les contrôles
Spring Security restent la frontière d'autorisation.

`CLIENT` crée et consulte ses crédits, notifications et liaison Telegram. Les
requêtes SQL filtrent par `Jwt.subject`. Les mises à jour de notifications vérifient
aussi le propriétaire. Un objet appartenant à un autre client retourne 404.
`ADVISOR` consulte le tableau de bord et décide avec un motif obligatoire. Les
commandes Axon refusent les transitions depuis un statut définitif. Les anciennes
fonctions bénéficiaires/virements restent des données partagées de démonstration
pour les utilisateurs authentifiés ; elles ne représentent pas des comptes réels.

## Telegram et MCP

- Le jeton de liaison contient 256 bits aléatoires, n'est stocké qu'en SHA-256,
  expire en cinq minutes et est consommé atomiquement. Un compte Telegram ne peut
  pas être lié simultanément à deux clients.
- Seuls les messages privés reçus via l'API Telegram sont acceptés. L'ID de
  l'expéditeur doit correspondre à celui du chat privé. Aucun endpoint public
  n'accepte un ID Telegram arbitraire pour soumettre un crédit.
- Le montant, la durée et le nonce du récapitulatif sont enregistrés côté serveur.
  Seul le bouton correspondant à ce nonce déclenche la commande. Annulation,
  expiration, redémarrage et dissociation invalident les anciens parcours.
- Chaque invocation MCP porte une capacité RS256 de 45 secondes, vérifiée avec
  la clé publique du chatbot. `issuer=ebank-chatbot`, audience `credit-mcp`, scope
  `credit.submit` ou `credit.read`. La soumission est liée au montant, à la durée
  et au `confirmationId`. Le `sub` vient uniquement de la liaison vérifiée.
- Les arguments MCP n'acceptent pas `ownerId`, `clientId` ou un autre propriétaire.
  L'outil de suivi n'accepte aucun argument. Répéter une confirmation valide ne
  recrée pas de crédit : la référence est déterminée par propriétaire + nonce.
- Le LLM web conserve exclusivement les quatre outils de lecture historiques,
  sous une audience distincte `legacy-mcp`. Il ne décide pas du parcours Telegram
  et ne possède pas l'outil de soumission.
- La clé privée est montée seulement dans le chatbot. Les services métier ont
  uniquement la clé publique. Aucun endpoint MCP ne passe par la Gateway.

## Services et messages

Axon utilise un jeton applicatif `USE_CONTEXT@default` ; le jeton administratif
sert seulement à son initialisation. Kafka utilise SASL/PLAIN et les bases exigent
un mot de passe. Le déploiement complet n'expose pas les bases, Kafka ou les APIs
métier hors du réseau Compose. Les accès locaux sont liés à la boucle locale.

Projection et outbox partagent une transaction SQL. Un `eventId` UUID est stable
en cas de réémission ; la notification utilise cet identifiant comme clé primaire.
Le consommateur ne valide son offset qu'après la transaction SQL. Une panne
provoque une reprise sans suppression automatique du message. La rétention est
configurée à sept jours ; un arrêt dépassant cette durée nécessite une restauration
ou une procédure de rattrapage métier.

## Périmètre local

Le projet fournit une démonstration, pas un déploiement bancaire de production.
HTTP local, SASL/PLAIN sans TLS et Keycloak `start-dev` sont volontairement réservés
à la machine de développement. Avant exposition réseau : TLS, gestionnaire de
secrets, comptes séparés et ACL Kafka par service, certificats internes, rotation
de clés, migrations SQL versionnées, sauvegardes, quotas et supervision sont à
mettre en place. Le password grant du client `ebank-demo-cli` doit être désactivé
hors des tests locaux. Un seul poller Telegram est supporté par token de bot.

Les valeurs privées de `.env`, `.local-secrets/` et `.local-run/` ne doivent pas être
versionnées. Les journaux Telegram masquent volontairement les détails HTTP dont
l'URL peut contenir le token du bot. Les tests automatisés utilisent des clés et
identités de test, sans appel au fournisseur OpenAI ni à Telegram.
