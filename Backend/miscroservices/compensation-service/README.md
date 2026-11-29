# 💰 compensation-service (MS4)

Calcul automatique de l'indemnisation d'un sinistre accepté, historique des calculs (audit) et paiement simulé.
Responsable : **Aziz Jouini**.

| | |
|---|---|
| Technologie | Spring Boot 4.2 · Spring Cloud 2026.0 · Java 17 |
| Port · nom Eureka | `8084` · `COMPENSATION-SERVICE` |
| Base | MySQL `compensation_db` (créée au démarrage, `ddl-auto=update`) |
| Route Gateway | `/api/compensations/**` |
| Appelle | contract-service (S3, OpenFeign + Resilience4j) |
| Consomme | `claim.approved` |
| Publie | `compensation.created`, `compensation.paid` |

## ▶️ Démarrage

Prérequis : MySQL sur `localhost:3306` (root, mot de passe vide), RabbitMQ sur `localhost:5672` (guest/guest), Eureka (`discovery`) sur `8761`.

```bash
# RabbitMQ si besoin (console : http://localhost:15672, guest/guest)
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management

./mvnw spring-boot:run
```

- Swagger UI : http://localhost:8084/swagger-ui.html · OpenAPI : http://localhost:8084/v3/api-docs
- Santé : http://localhost:8084/actuator/health (base, RabbitMQ, Eureka)

> Sans RabbitMQ, le service démarre et l'API répond, mais `/actuator/health` est `DOWN` et l'instance apparaît DOWN dans Eureka : normal, il ne peut pas recevoir `claim.approved`.

## 🧮 Règle de calcul

```
approvedAmount = min( max(0, montant réclamé − franchise), plafond )
```

Un contrat couvre plusieurs garanties (ex. AUTO : *Dommages collision* 5000 / 200, *Vol et incendie* 15000 / 500)
et un sinistre ne précise pas laquelle s'applique. La règle est appliquée **à chaque garantie du contrat** et
**la plus favorable à l'assuré** est retenue (à égalité : plus petite franchise, puis plus petit id).
Chaque calcul est conservé dans `CompensationCalculation` (garantie retenue et formule en clair).

Exemple du dossier : 1800 réclamés → collision : min(1600, 5000) = **1600** ; vol : min(1300, 15000) = 1300 → **1600 accordés** (franchise 200, plafond 5000).

## 🔄 Cycle de vie

```
claim.approved ──▶ CALCULATED ──(agent valide)──▶ APPROVED ──(paiement simulé)──▶ PAID ──▶ compensation.paid
                       │                              │
                       └──────────▶ CANCELLED ◀───────┘   (motif obligatoire)
```

Toute autre transition → `409`. Le recalcul n'est possible qu'en `CALCULATED`.

## 📚 API

Identité (en attendant Keycloak, même convention que contract et claim) : en-têtes `X-User-Id` (sub Keycloak) et `X-User-Role` (`CLIENT`, `AGENT`, `ADMIN`).

| Méthode et URI | Description | Codes | Accès |
|---|---|---|---|
| GET `/api/compensations/claim/{claimId}` | Indemnisation d'un sinistre | 200 · 403 · 404 | propriétaire · AGENT · ADMIN |
| GET `/api/compensations/{id}` | Détail | 200 · 403 · 404 | propriétaire · AGENT · ADMIN |
| GET `/api/compensations/user/{userId}` | Indemnisations d'un client | 200 · 403 | propriétaire · AGENT · ADMIN |
| GET `/api/compensations?status=` | Liste filtrée | 200 · 400 · 403 | AGENT · ADMIN |
| POST `/api/compensations/{id}/recalculate` | Relancer le calcul (S3) | 200 · 403 · 404 · 409 · 503 | AGENT |
| PATCH `/api/compensations/{id}/status` | Valider / payer / annuler | 200 · 400 · 403 · 404 · 409 | AGENT |
| GET `/api/compensations/{id}/calculations` | Historique des calculs | 200 · 403 · 404 | AGENT · ADMIN |
| GET `/api/compensations/hello` | Test de vie | 200 | tous |

Il n'y a **pas de POST de création** : une indemnisation naît uniquement de `claim.approved`.
Erreurs au format RFC 7807 (`application/problem+json`).

```http
PATCH /api/compensations/77/status
X-User-Id: agent-1
X-User-Role: AGENT
Content-Type: application/json

{ "status": "APPROVED", "reason": "Dossier complet" }
```

## 📨 Événements (exchange `insursmart.events`, topic)

Format commun du dossier : `{ eventId, eventType, occurredAt, producer, payload }`.

**Consommé : `claim.approved`** → file `compensation.claim-approved`

```json
{ "eventId": "3f1c9a2e-...", "eventType": "claim.approved", "occurredAt": "2026-11-06T10:15:00Z",
  "producer": "claim-service",
  "payload": { "claimId": 501, "userId": "abc-123", "contractId": 102, "estimatedDamage": 1800.00 } }
```

Le payload seul (sans enveloppe) est aussi accepté.

**Publiés** (après le commit de la transaction, messages JSON persistants, `messageId` = `eventId`) :

| Routing key | Quand | Payload |
|---|---|---|
| `compensation.created` | calcul enregistré | `compensationId, claimId, userId, contractId, approvedAmount, status` |
| `compensation.paid` | passage à `PAID` | idem (`status` = `PAID`) |

`userId` et `contractId` sont ajoutés aux champs du dossier pour que notification-service sache qui notifier sans appeler personne.

### Fiabilité

| Situation | Comportement |
|---|---|
| `claim.approved` reçu deux fois | ignoré : une seule indemnisation par sinistre (`claimId` unique) |
| contract-service indisponible | calcul reporté : nouvel essai après 2 s puis 4 s (file `compensation.claim-approved.retry`), **DLQ** `compensation.claim-approved.dlq` au 3e échec |
| contrat inconnu, sans garantie, message illisible ou incomplet | DLQ directement (inutile de rejouer), motif dans l'en-tête `x-failure-reason` |
| erreur imprévue | message rejeté sans remise en file → DLQ |

claim-service n'est jamais bloqué : il publie et continue.

### Tester sans claim-service

Console RabbitMQ → *Exchanges* → `insursmart.events` → *Publish message* : routing key `claim.approved`,
propriété `content_type` = `application/json`, et le JSON ci-dessus avec un `contractId` existant dans contract-service.
Puis `GET /api/compensations/claim/501`.

## 🔗 S3 : lecture de la franchise et du plafond

`ContractClient` (OpenFeign, nom Eureka `contract-service`) lit **l'endpoint existant** `GET /api/contracts/{id}`,
qui renvoie déjà les garanties du contrat : aucune modification n'est demandée à contract-service.
Le service s'identifie avec `X-User-Id: compensation-service` et `X-User-Role: AGENT` (lecture des contrats),
à remplacer par un jeton de service en S8.

Résilience : timeout Feign 2 s, circuit breaker `contractService` (Resilience4j, mêmes réglages que contract et claim),
fallback → `503` en synchrone, calcul reporté pour un événement. Un contrat inconnu (`404`) n'ouvre pas le circuit.

## ✅ Tests

```bash
./mvnw test
```

26 tests sur H2 en mémoire (mode MySQL) : MySQL, RabbitMQ, Eureka et contract-service ne sont pas nécessaires
(contract-service et RabbitTemplate sont simulés).
- `CompensationCalculatorTest` : règle de calcul, plafond, franchise, meilleure garantie, arrondis.
- `CompensationApiIntegrationTest` : parcours `claim.approved` → calcul → `compensation.created` → validation → paiement → `compensation.paid`, idempotence, retry et DLQ, droits d'accès, transitions interdites, recalcul et audit, Swagger.

## 🗂️ Structure

```
tn.esprit.insursmart.compensationservice
├── client/       ContractClient (OpenFeign), ContractClientConfig, ContractView, GuaranteeView
├── config/       RabbitConfig, ResilienceConfig, OpenApiConfig, Roles
├── controller/   CompensationController
├── dto/          CompensationResponse, CalculationResponse, StatusUpdateRequest
├── entity/       Compensation, CompensationCalculation, CompensationStatus
├── exception/    GlobalExceptionHandler (RFC 7807) et exceptions métier
├── mapper/       CompensationMapper
├── messaging/    ClaimApprovedListener, CompensationEventPublisher, enveloppe et payloads
├── repository/   Spring Data JPA
└── service/      CompensationService, CompensationCalculator, ContractGateway
```
