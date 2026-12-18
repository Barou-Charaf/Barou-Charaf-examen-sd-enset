# Architecture E-Bank

```mermaid
flowchart TB
    CLIENT[Client Angular] -->|OIDC Authorization Code + PKCE| KC[Keycloak :8180]
    ADVISOR[Conseiller Angular] -->|ADVISOR| KC
    CLIENT -->|JWT banking-api| GW[API Gateway :8080]
    ADVISOR -->|JWT banking-api| GW
    GW --> B[Bénéficiaires :8081]
    GW --> T[Virements :8082]
    GW --> C[Crédits :8084]
    GW --> N[Notifications :8085]
    GW --> CHAT[Chatbot :8083]
    B & T & C -->|Commandes / événements / requêtes + jeton applicatif| AXON[Axon Server / Event Store]
    B --> BDB[(PostgreSQL bénéficiaires)]
    T --> TDB[(PostgreSQL virements)]
    C -->|Projection et outbox dans une transaction| CDB[(PostgreSQL crédits + outbox)]
    CDB --> PUB[Publication après commit + acquittement broker]
    PUB -->|key = référence, eventId UUID| K[Kafka SASL : credit.created.v1 / credit.decision.v1]
    K -->|Groupe durable : credit-notifications-v1| N
    N -->|eventId unique, commit avant ack| NDB[(PostgreSQL notifications)]
    TG[Telegram] -->|Long polling HTTPS, conversations privées| CHAT
    CHAT --> LINK[(PostgreSQL liens hachés, conversations, updates)]
    CHAT -->|MCP signé : identité, montant, durée, confirmation liés| C
    CHAT -->|MCP signés, quatre outils de lecture| B & T
    CHAT -->|Chat web facultatif, sans outil de création| AI[OpenAI]
    CFG[Config Server :8888 / application.properties] -.-> B & T & C & N & CHAT & GW
    DISC[Eureka :8761] -.-> B & T & C & N & CHAT & GW
    KC --> KDB[(PostgreSQL Keycloak)]
```

## Demande Telegram

```mermaid
sequenceDiagram
    participant U as Client Angular authentifié
    participant Chat as Chatbot
    participant TG as Telegram privé
    participant Credit as Outil MCP crédit
    participant Axon as Axon / projection
    U->>Chat: POST /api/telegram/link-token + JWT
    Chat-->>U: Lien aléatoire (5 min, stocké haché)
    TG->>Chat: /start link_TOKEN (identité Telegram reçue de son API)
    Chat->>Chat: Consommer le token et lier sub ↔ Telegram ID
    TG->>Chat: /credit, montant, durée
    Chat-->>TG: Récapitulatif + bouton lié à un nonce
    alt Annulation, expiration, redémarrage ou ancien nonce
        Chat-->>TG: Aucun appel de création
    else Bouton explicite valide
        Chat->>Credit: tools/call submit_credit + capacité RS256 de 45 s
        Credit->>Credit: Vérifier signature, issuer, audience, scope et paramètres liés
        Credit->>Axon: Commande idempotente, propriétaire = JWT sub
        Axon-->>Credit: Événement persisté / référence
        Credit-->>Chat: Référence
        Chat-->>TG: Référence de demande
    end
```

Les tables métier ne remplacent pas l'Event Store Axon. Les projections restent
éventuellement cohérentes ; les interfaces attendent leur apparition sans renvoyer
la commande. Les lignes d'outbox sont conservées pour l'audit et pour éviter une
republication lors d'une reconstruction de projection.

La livraison Kafka est **au moins une fois**. Une panne entre l'acquittement Kafka
et le marquage d'outbox peut republier le même `eventId`. La clé primaire de la
notification empêche un doublon ; le consommateur n'acquitte qu'après commit SQL.
Les offsets du groupe et les volumes Kafka permettent la reprise, dans la limite
explicite de rétention de 7 jours. Une erreur de stockage est réessayée sans
abandon automatique du message.
