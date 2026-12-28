<div align="center">

# 🛡️ InsurSmart

### Plateforme de gestion des assurances en architecture microservices

*Souscrire, déclarer, suivre, être indemnisé : tout le parcours d'assurance, en ligne et traçable.*

<br>

[![CI](https://github.com/Hibabenamara/InsurSmart-4Actuariat-g4/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Hibabenamara/InsurSmart-4Actuariat-g4/actions/workflows/ci.yml)

![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud-Gateway_·_Eureka_·_Config-6DB33F?style=for-the-badge&logo=spring&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.12-3776AB?style=for-the-badge&logo=python&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-009688?style=for-the-badge&logo=fastapi&logoColor=white)

![Angular](https://img.shields.io/badge/Angular-DD0031?style=for-the-badge&logo=angular&logoColor=white)
![Keycloak](https://img.shields.io/badge/Keycloak-OAuth2_·_OIDC-4D4D4D?style=for-the-badge&logo=keycloak&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-FF6600?style=for-the-badge&logo=rabbitmq&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-47A248?style=for-the-badge&logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker_Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)

![Statut](https://img.shields.io/badge/statut-conception_validée_·_développement_en_cours-blue?style=flat-square)
![Module](https://img.shields.io/badge/ESPRIT-Module_AWD_2026--2027-c0392b?style=flat-square)
![Microservices](https://img.shields.io/badge/microservices-5-6DB33F?style=flat-square)

**[Le projet](#-le-projet)** ·
**[Architecture](#-architecture)** ·
**[Microservices](#-les-microservices)** ·
**[Communications](#-communications)** ·
**[Gateway & Circuit Breaker](#-api-gateway--circuit-breaker)** ·
**[Démarrage](#-démarrage-rapide)** ·
**[API](#-api)** ·
**[Équipe](#-équipe)**

</div>

---

## 📌 Le projet

Les démarches d'assurance passent par plusieurs étapes, souvent traitées par téléphone, e-mail ou papier : souscrire, consulter son contrat, déclarer un sinistre, envoyer les justificatifs, attendre la décision, puis l'indemnisation. Le client ne sait jamais où en est son dossier.

**InsurSmart** réunit tout ce parcours dans une seule application Web, construite en microservices :

| | Fonctionnalité | Qui |
|:-:|---|---|
| 📝 | Demande de souscription, validée par un agent : le contrat passe de `DRAFT` à `ACTIVE` | Client · Agent |
| 📄 | Consultation des contrats et de leurs garanties | Client |
| 🚨 | Déclaration d'un sinistre avec pièces jointes, sur un contrat **vérifié éligible** | Client |
| ⚖️ | Examen du dossier, puis acceptation ou refus motivé | Agent |
| 💰 | **Calcul automatique** de l'indemnisation à partir de la franchise et du plafond | Système |
| 🔔 | Notification à chaque étape et **timeline** complète du dossier | Système |
| ⚙️ | Gestion du catalogue (types d'assurance, garanties), des utilisateurs et des rôles | Admin |

> **Règle de calcul** : `approvedAmount = min( max(0, montant réclamé − franchise), plafond )`
> Une seule indemnisation par sinistre (`claimId` unique), et uniquement pour un sinistre `APPROVED`.

---

## 🏗️ Architecture

<div align="center">
  <img src="Documentation/Diagrams/architecture-globale.png" alt="Architecture globale InsurSmart" width="100%">
</div>

<details>
<summary><b>🔎 Vue simplifiée (rendue directement par GitHub)</b></summary>

```mermaid
flowchart LR
    FE["🖥️ Frontend Angular<br/>:4200"]
    KC["🔐 Keycloak<br/>:8180"]

    subgraph PRIVE["🔒 Réseau privé Docker · insursmart-net"]
        GW["🚪 API Gateway<br/>:8086"]
        EU["📒 Eureka<br/>:8761"]
        CS["⚙️ Config Server<br/>:8888"]
        MQ{{"🐇 RabbitMQ<br/>insursmart.events"}}

        C1["👤 client-service<br/>:8081"] --- D1[("H2")]
        C2["📄 contract-service<br/>:8082"] --- D2[("MySQL")]
        C3["🚨 claim-service<br/>:8083"] --- D3[("MySQL")]
        C4["💰 compensation-service<br/>:8084"] --- D4[("MySQL")]
        C5["🔔 notification-service<br/>Python · :8085"] --- D5[("MongoDB")]
    end

    FE -- "login → JWT" --> KC
    FE -- "HTTPS + Bearer JWT" --> GW
    GW -. "clés JWKS" .-> KC
    GW -- "lb://" --> C1 & C2 & C3 & C4 & C5

    C2 -- "Feign S1" --> C1
    C3 -- "Feign S2" --> C2
    C4 -- "Feign S3" --> C2

    C1 & C2 & C3 & C4 -. "publient" .-> MQ
    MQ -. "consomment" .-> C3 & C4 & C5
```

</details>

### Principes appliqués

- 🧩 **Un contexte borné = un microservice = une base.** Aucune table partagée, aucune clé étrangère entre services : seulement des identifiants (`userId`, `contractId`, `claimId`).
- 🚪 **Un seul point d'entrée.** Le frontend ne parle qu'à l'API Gateway, qui valide le JWT et route par nom Eureka (`lb://CLAIM-SERVICE`).
- 🔁 **Synchrone pour décider, asynchrone pour informer.** OpenFeign quand la réponse est nécessaire pour continuer, RabbitMQ pour diffuser un fait accompli.
- 🛡️ **Tolérance aux pannes.** Timeout, retry et circuit breaker (Resilience4j) ; files durables, DLQ et consommateurs idempotents.
- 🔒 **Endpoints internes protégés.** Les appels inter-services passent par `/internal/**`, que la Gateway ne route jamais.
- 🌍 **Polyglotte.** Quatre services Spring Boot et un service Python / FastAPI : Eureka et RabbitMQ sont indépendants du langage.

---

## 🧱 Les microservices

| | Service | Responsabilité | Techno | Port | Base | Nom Eureka |
|:-:|---|---|---|:-:|---|---|
| 👤 | **client-service** | Profils clients, adresse, préférences ; lien avec le compte Keycloak | Spring Boot 3 | `8081` | H2 | `CLIENT-SERVICE` |
| 📄 | **contract-service** | Catalogue, garanties, souscriptions, contrats ; source de vérité sur la couverture | Spring Boot 4 | `8082` | MySQL `contract_db` | `CONTRACT-SERVICE` |
| 🚨 | **claim-service** | Déclaration, pièces jointes, workflow de statuts, décision de l'agent | Spring Boot 3 | `8083` | MySQL `claim_db` | `CLAIM-SERVICE` |
| 💰 | **compensation-service** | Calcul automatique, historique des calculs, paiement simulé | Spring Boot 3 | `8084` | MySQL `compensation_db` | `COMPENSATION-SERVICE` |
| 🔔 | **notification-service** | Notifications e-mail / in-app, timeline des sinistres | Python 3.12 · FastAPI | `8085` | MongoDB `notification_db` | `NOTIFICATION-SERVICE` |

<details>
<summary><b>🛠️ Services d'infrastructure</b></summary>

| Composant | Technologie | Port | Rôle |
|---|---|:-:|---|
| **api-gateway** | Spring Cloud Gateway | `8086` | Point d'entrée unique, routage `lb://`, Swagger unifié |
| **eureka-server** | Spring Cloud Netflix Eureka | `8761` | Registre et découverte des services |
| **config-server** | Spring Cloud Config | `8888` | Configuration centralisée lue dans `config-repo/` |
| **Keycloak** | Keycloak (realm `insursmart`) | `8180` | Authentification OAuth2 / OIDC, rôles `CLIENT`, `AGENT`, `ADMIN` |
| **RabbitMQ** | RabbitMQ management | `5673` / `15673` *(interne `5672` / `15672`)* | Exchange topic `insursmart.events`, files durables, DLQ |
| **Frontend** | Angular + keycloak-angular | `4200` | Interface Client, Agent, Admin |

</details>

### Modèle du domaine

<div align="center">
  <img src="Documentation/Diagrams/domaine-par-service.png" alt="Diagramme de classes par domaine" width="100%">
  <br><sub>Un cadre par microservice. En gras : les identifiants venant d'un autre domaine.</sub>
</div>

---

## 🔄 Communications

### Synchrones · OpenFeign

| # | Appel | Endpoint | Si le service appelé tombe |
|:-:|---|---|---|
| S1 | contract → client | `GET /internal/clients/{userId}/exists` | `503`, aucune souscription créée |
| S2 | claim → contract | `GET /internal/contracts/{id}/eligibility?userId=&incidentDate=` | `503`, aucun sinistre créé |
| S3 | compensation → contract | `GET /internal/contracts/{id}/guarantees` | Calcul reporté : retry, puis DLQ |

### Asynchrones · RabbitMQ (`insursmart.events`, type topic)

| Routing key | Producteur | Consommateurs |
|---|---|---|
| `client.registered` · `client.updated` | client | notification |
| `subscription.requested` · `contract.activated` | contract | notification |
| `claim.created` · `claim.rejected` | claim | notification |
| `claim.approved` | claim | **compensation**, notification |
| `compensation.created` | compensation | notification |
| `compensation.paid` | compensation | **claim** (statut `PAID`), notification |

<details>
<summary><b>📨 Format commun d'un événement</b></summary>

```json
{
  "eventId": "3f1c9a2e-8b7d-4c1e-9f0a-2d6b5e8c7a41",
  "eventType": "claim.created",
  "occurredAt": "2026-11-06T10:15:00Z",
  "producer": "claim-service",
  "payload": { "claimId": 501, "userId": "abc-123", "contractId": 102, "status": "PENDING" }
}
```

L'`eventId` rend les consommateurs **idempotents** : un message livré deux fois ne produit qu'un seul effet.

</details>

### Le scénario clé : du sinistre au paiement

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    actor A as Agent
    participant CL as claim-service
    participant CO as contract-service
    participant MQ as RabbitMQ
    participant CP as compensation-service
    participant NO as notification-service

    C->>CL: POST /api/claims (via la Gateway)
    CL->>CO: Feign · eligibility
    CO-->>CL: eligible = true
    CL-->>C: 201 Created · PENDING
    CL-)MQ: claim.created
    MQ-)NO: notification + timeline
    A->>CL: PATCH /api/claims/{id}/decision · APPROVED
    CL-)MQ: claim.approved
    MQ-)CP: claim.approved
    CP->>CO: Feign · guarantees
    CO-->>CP: franchise, plafond
    CP-)MQ: compensation.created
    A->>CP: PATCH /api/compensations/{id}/status · PAID
    CP-)MQ: compensation.paid
    MQ-)CL: sinistre → PAID
    MQ-)NO: le client est notifié
```

<details>
<summary><b>🔀 Cycle de vie d'un sinistre</b></summary>

```mermaid
stateDiagram-v2
    direction LR
    [*] --> PENDING : déclaration (contrat éligible)
    PENDING --> UNDER_REVIEW : l'agent examine
    UNDER_REVIEW --> APPROVED : accepté
    UNDER_REVIEW --> REJECTED : refusé (motif)
    APPROVED --> PAID : compensation.paid
    REJECTED --> [*]
    PAID --> [*]
```

</details>

---

## 🚪 API Gateway & Circuit Breaker

Configuration dynamique via Eureka, routage par nom de service (`lb://CLAIM-SERVICE`) et Circuit Breaker Resilience4j avec fallback. Captures réalisées sur **claim-service**.

### 1. Découverte dynamique (Eureka)

Deux instances de `CLAIM-SERVICE` enregistrées (`localhost:8083` et `localhost:8087`), avec la Gateway sur le port **8086**.

<div align="center">
  <img src="Documentation/captures/01-eureka-deux-instances-claim-service.png" alt="Tableau de bord Eureka : deux instances CLAIM-SERVICE" width="100%">
</div>

### 2. Routage via l'API Gateway

`GET http://localhost:8086/api/claims/hello` est routé vers le microservice par son nom Eureka, sans IP ni port en dur.

<div align="center">
  <img src="Documentation/captures/02-gateway-routage-claim-port-8083.png" alt="Routage Gateway vers claim-service port 8083" width="100%">
</div>

### 3. Load balancing

Deux appels successifs au même endpoint Gateway : les requêtes sont réparties entre les instances **8083** et **8087**.

| Instance 1 | Instance 2 |
|:---:|:---:|
| ![Load balancing port 8083](Documentation/captures/02-gateway-routage-claim-port-8083.png) | ![Load balancing port 8087](Documentation/captures/03-gateway-load-balancing-claim-port-8087.png) |

### 4. Circuit Breaker et fallback

Après arrêt des instances `claim-service`, la Gateway ouvre le circuit `claimCB` et renvoie le fallback JSON (`degraded: true`) au lieu d'une erreur brute.

<div align="center">
  <img src="Documentation/captures/04-circuit-breaker-fallback-claim.png" alt="Fallback Resilience4j lorsque claim-service est indisponible" width="100%">
</div>

---

## 🚀 Démarrage rapide

### Prérequis

| Outil | Version |
|---|---|
| Docker et Docker Compose | récents |
| Java (JDK) | 17 |
| Maven | 3.9+ (ou le wrapper `./mvnw`) |
| Python | 3.12 |
| Node.js | 20+ (frontend) |

### Option 1 · Tout l'environnement avec Docker

```bash
git clone https://github.com/<compte>/insursmart-<classe>-g<numero>.git
cd insursmart-<classe>-g<numero>
docker compose up --build
```

### Option 2 · En local, service par service

```bash
# 1. Infrastructure (bases, RabbitMQ, Keycloak)
docker compose up -d mysql-contract mysql-claim mysql-compensation mongodb rabbitmq keycloak

# 2. Dans cet ordre
cd Backend/config-server && ./mvnw spring-boot:run
cd Backend/eureka-server && ./mvnw spring-boot:run
cd Backend/api-gateway   && ./mvnw spring-boot:run

# 3. Les microservices Spring Boot (un terminal chacun)
cd Backend/client-service && ./mvnw spring-boot:run      # idem pour contract, claim, compensation

# 4. Le microservice Python
cd Backend/notification-service
python -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8085

# 5. Le frontend
cd Frontend && npm install && ng serve
```

### 🔗 URL utiles

| Service | URL |
|---|---|
| 🖥️ Frontend | http://localhost:4200 |
| 🚪 API Gateway | http://localhost:8086 |
| 📘 Swagger unifié (via la Gateway) | http://localhost:8086/swagger-ui.html |
| 📒 Tableau de bord Eureka | http://localhost:8761 |
| ⚙️ Config Server | http://localhost:8888/claim-service/docker |
| 🔐 Console Keycloak | http://localhost:8180 |
| 🐇 Console RabbitMQ | http://localhost:15673 *(AMQP : `localhost:5673`, compte `insursmart` / `insursmart`)* |
| 📘 Swagger d'un service Spring Boot (mode debug) | http://localhost:808X/swagger-ui.html |
| 📗 Swagger de notification-service | http://localhost:8085/swagger-ui |

<details>
<summary><b>👥 Comptes de test (realm <code>insursmart</code>)</b></summary>

| Rôle | Utilisateur | Mot de passe |
|---|---|---|
| CLIENT | `[client1]` | `[à définir]` |
| AGENT | `[agent1]` | `[à définir]` |
| ADMIN | `[admin1]` | `[à définir]` |

Le realm est exporté en JSON et importé automatiquement au démarrage du conteneur Keycloak.

</details>

---

## 📡 API

Toutes les routes passent par la Gateway (`http://localhost:8086`) avec l'en-tête `Authorization: Bearer <jwt>`.

| Préfixe | Service | Exemples |
|---|---|---|
| `/api/clients/**` | client-service | `GET /api/clients/me` · `PUT /api/clients/me/preferences` |
| `/api/insurance-types/**` · `/api/subscriptions/**` · `/api/contracts/**` | contract-service | `POST /api/subscriptions` · `PATCH /api/subscriptions/{id}/decision` |
| `/api/claims/**` | claim-service | `POST /api/claims` · `GET /api/claims` · `PUT /api/claims/{id}` · `DELETE /api/claims/{id}` · `PATCH /api/claims/{id}/decision` |
| `/api/compensations/**` | compensation-service | `GET /api/compensations/claim/{claimId}` |
| `/api/notifications/**` · `/api/timeline/**` | notification-service | `GET /api/notifications/me` · `GET /api/timeline/claims/{id}` |
| `/internal/**` | — | ⛔ jamais routé par la Gateway |

<details>
<summary><b>🧪 Exemple : déclarer un sinistre</b></summary>

```http
POST /api/claims HTTP/1.1
Host: localhost:8086
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "contractId": 102,
  "incidentDate": "2026-11-05",
  "description": "Collision à faible vitesse",
  "incidentLocation": "Tunis",
  "estimatedDamage": 1800.00
}
```

```http
HTTP/1.1 201 Created
{ "id": 501, "status": "PENDING", "createdAt": "2026-11-06T10:15:00" }
```

Puis, une fois le sinistre accepté, l'indemnisation est créée automatiquement :

```http
GET /api/compensations/claim/501  ->  200 OK
{ "id": 77, "claimId": 501, "claimedAmount": 1800.00, "deductible": 200.00,
  "coverageLimit": 5000.00, "approvedAmount": 1600.00, "status": "CALCULATED" }
```

</details>

Les erreurs suivent la norme **RFC 7807** (`application/problem+json`) : `status`, `title`, `detail`, et la liste des champs invalides pour une erreur `400`.

---

### 🚨 claim-service (détail)

> Responsable : Hiba Ben Amara · Spring Boot 4.2.0 · port `8083` · MySQL `claim_db` · Eureka `CLAIM-SERVICE` · Config Server (`:8888`)

**Endpoints publics (via la Gateway `:8086`, jeton Keycloak requis sauf mention)**

| Méthode | URL | Rôle | Codes HTTP | Description |
|---|---|---|---|---|
| GET | `/api/claims/hello` | public | `200` | Test (message Config Server + port de l'instance) |
| POST | `/api/claims` | CLIENT · AGENT · ADMIN | `201` · `400` · `401` · `409` · `503` | Déclaration (vérifie le contrat via **S2 OpenFeign**, publie `claim.created`) |
| GET | `/api/claims` | CLIENT · AGENT · ADMIN | `200` · `401` | Liste (ses sinistres pour `CLIENT`, tous pour `AGENT`/`ADMIN`) |
| GET | `/api/claims/{id}` | propriétaire · AGENT · ADMIN | `200` · `401` · `403` · `404` | Détail d'un sinistre |
| PUT | `/api/claims/{id}` | propriétaire · AGENT · ADMIN | `200` · `400` · `401` · `403` · `404` · `409` · `503` | Modification d'un sinistre (`PENDING` uniquement) |
| DELETE | `/api/claims/{id}` | propriétaire · AGENT · ADMIN | `204` · `401` · `403` · `404` · `409` | Suppression / annulation (`PENDING` uniquement) |
| POST | `/api/claims/{id}/documents` | propriétaire · AGENT · ADMIN | `201` · `400` · `401` · `403` · `404` · `409` · `413` | Ajout de pièce jointe (max 5 MB, volume `claim-uploads`) |
| PATCH | `/api/claims/{id}/review` | AGENT · ADMIN | `200` · `401` · `403` · `404` · `409` | Prise en charge (`PENDING → UNDER_REVIEW`) |
| PATCH | `/api/claims/{id}/decision` | AGENT · ADMIN | `200` · `400` · `401` · `403` · `404` · `409` | `APPROVED` ou `REJECTED` (motif obligatoire ; publie `claim.approved` / `claim.rejected`) |
| GET | `/api/claims/{id}/history` | propriétaire · AGENT · ADMIN | `200` · `401` · `403` · `404` | Chronologie des statuts et modifications |

**Communication**

- **Synchrone S2 (OpenFeign)** : `@FeignClient(name = "contract-service")` → `GET /internal/contracts/{id}/eligibility?userId=&incidentDate=`. `ErrorDecoder` : `404` = contrat introuvable (ne déclenche pas le circuit breaker). Circuit breaker Resilience4j : `contract-service` indisponible → **`503` (fallback)**.
- **Asynchrone (RabbitMQ)** : publication sur `insursmart.events` après commit (`claim.created`, `claim.approved`, `claim.rejected`) ; consommation idempotente sur `claim.compensation-paid` (`compensation.paid` → statut `PAID`).
- **Config Server (bonus)** : propriétés externalisées dans `config-repo/claim-service*.properties`, rafraîchissement à chaud via `POST /actuator/refresh`.

---

### 📄 contract-service (détail)

> Responsable : Layla Jendoubi · Spring Boot 4.2.0 · port `8082` · MySQL `contract_db` · Eureka `CONTRACT-SERVICE`

**Endpoints publics (via la Gateway `:8086`, jeton Keycloak requis sauf mention)**

| Méthode | URL | Rôle | Description |
|---|---|---|---|
| GET | `/api/contracts/hello` | public | Test (port de l'instance) |
| GET | `/api/insurance-types` · `/{id}` · `/{id}/guarantees` | public | Catalogue et garanties |
| POST · PUT · DELETE | `/api/insurance-types/**` | ADMIN | Gestion du catalogue |
| POST | `/api/subscriptions` | CLIENT | Demande de souscription (vérifie le client via **S1**) |
| GET | `/api/subscriptions/me` | CLIENT | Mes demandes |
| GET | `/api/subscriptions?status=SUBMITTED` | AGENT · ADMIN | Demandes à traiter |
| PATCH | `/api/subscriptions/{id}/decision` | AGENT · ADMIN | `APPROVED` (crée le contrat) ou `REJECTED` (motif obligatoire) |
| GET | `/api/contracts/client/{userId}` | propriétaire · AGENT | Contrats d'un client |
| GET | `/api/contracts` · `/{id}` | AGENT · ADMIN / propriétaire | Liste et détail |
| PATCH | `/api/contracts/{id}/status` | AGENT · ADMIN | `DRAFT → ACTIVE → SUSPENDED / EXPIRED` |
| DELETE | `/api/contracts/{id}` | ADMIN | Suppression |

**Endpoints internes** (service à service via Eureka, **non routés par la Gateway**, sans jeton)

| Appel | URL | Réponse |
|---|---|---|
| **S2** claim → contract | `GET /internal/contracts/{id}/eligibility?userId=&incidentDate=` | `{contractId, eligible, reason}` · `404` si inconnu |
| **S3** compensation → contract | `GET /internal/contracts/{id}/guarantees` | contrat + garanties (`coverageLimit`, `deductible`) |

**Communication**

- **Synchrone S1 (OpenFeign)** : `@FeignClient(name = "client-service")` → `GET /internal/clients/{sub}/exists`. `ErrorDecoder` : `404` = client inconnu. Circuit breaker Resilience4j : client-service indisponible → **503** (fallback), aucune souscription créée.
- **Asynchrone (RabbitMQ)** : publication sur `insursmart.events` **après le commit** (`@TransactionalEventListener`), messages JSON persistants, format commun `{eventId, eventType, occurredAt, producer, payload}`.
    - `subscription.requested` : à chaque demande de souscription
    - `contract.activated` : à l'approbation d'une demande ou au passage d'un contrat à `ACTIVE`
    - file `notification.contract-events` (bindings `subscription.*` et `contract.*`) pour notification-service

**Sécurité** : OAuth2 Resource Server. Le JWT Keycloak (realm `insursmart`) est vérifié (signature, émetteur, expiration), les rôles de realm `CLIENT` / `AGENT` / `ADMIN` deviennent `ROLE_*`, et l'identité est le claim `sub`. Swagger : bouton **Authorize** (Bearer).

**Tester rapidement**

```powershell
# jeton client1
$t = (Invoke-RestMethod -Method Post -Uri "http://localhost:8180/realms/insursmart/protocol/openid-connect/token" -Body @{grant_type="password"; client_id="insursmart-web"; username="client1"; password="client1"}).access_token
# sans jeton -> 401 ; avec jeton -> 200
Invoke-RestMethod http://localhost:8086/api/subscriptions/me -Headers @{Authorization="Bearer $t"}
```

---

## 🔐 Sécurité

```text
Frontend ──(Authorization Code + PKCE)──▶ Keycloak ──▶ JWT (rôles)
    │
    └──(Bearer JWT)──▶ API Gateway : vérifie la signature (JWKS)  → 401 sinon
                           │
                           └──▶ Microservice : vérifie le rôle et la propriété → 403 sinon
                                   (userId du jeton = userId de la ressource)
```

- Aucun mot de passe stocké dans client-service : l'identité vient du `sub` Keycloak.
- Seuls le frontend, la Gateway et Keycloak sont exposés ; les services et les bases restent dans le réseau privé.

---

## 📂 Structure du dépôt

```text
insursmart-<classe>-g<numero>/
├── 📁 Backend/
│   ├── config-server/          Spring Cloud Config
│   ├── eureka-server/          registre des services
│   ├── api-gateway/            point d'entrée unique
│   ├── client-service/         MS1 · Spring Boot · H2
│   ├── contract-service/       MS2 · Spring Boot · MySQL
│   ├── claim-service/          MS3 · Spring Boot · MySQL
│   ├── compensation-service/   MS4 · Spring Boot · MySQL
│   └── notification-service/   MS5 · Python / FastAPI · MongoDB
├── 📁 Frontend/                application Angular
├── 📁 config-repo/             un fichier par service + application.properties commun
├── 📁 Documentation/
│   ├── Presentation/           support de la validation
│   ├── Diagrams/               architecture, domaine, classes, séquence, états
│   └── InsurSmart_Dossier_Technique.docx
├── 🐳 docker-compose.yml
└── 📘 README.md
```

<details>
<summary><b>🗂️ Organisation interne d'un microservice</b></summary>

**Spring Boot** (`tn.esprit.insursmart.<service>`)

```text
├── config/       OpenApiConfig, SecurityConfig, RabbitConfig, FeignConfig
├── controller/   endpoints REST documentés (Swagger)
├── dto/          records Request / Response validés (jamais d'entité exposée)
├── entity/       entités JPA
├── exception/    GlobalExceptionHandler, ResourceNotFoundException, ConflictException
├── mapper/       entité ↔ DTO
├── repository/   Spring Data JPA
├── service/      logique métier
├── client/       interfaces OpenFeign + fallback
└── messaging/    publishers et listeners RabbitMQ
```

**FastAPI** (`notification-service/app`)

```text
├── main.py       application, Swagger sur /swagger-ui
├── routers/      notifications, timeline
├── schemas.py    modèles Pydantic
├── services/     logique (idempotence, lecture)
├── repository/   MongoDB (motor)
├── messaging/    consommateur RabbitMQ (aio-pika)
└── security.py   validation du JWT Keycloak
```

</details>

---

## 🗺️ Feuille de route

- [x] **S1 – S3** · Sujet, découpage, contrats d'API, dépôt Git
- [x] **S4** · Validation de la conception : dossier, présentation, diagrammes, projets initialisés
- [ ] **S5** · Gateway, Eureka, Config Server, CRUD de chaque service
- [ ] **S6** · Appels synchrones OpenFeign + Resilience4j
- [ ] **S7** · Événements RabbitMQ et notification-service
- [ ] **S8** · Sécurité Keycloak et contrôle des rôles
- [ ] **S9** · Dockerisation complète et frontend
- [ ] **S10** · Démonstration et soutenance

---

## 👥 Équipe

| Membre | Microservice | Partie groupe |
|---|---|---|
| **[Étudiant 1]** | 👤 client-service | Keycloak et sécurité de la Gateway |
| **[Étudiant 2]** | 📄 contract-service | API Gateway, Eureka, Config Server |
| **[Étudiant 3]** | 🚨 claim-service | RabbitMQ, pages sinistres du frontend |
| **[Étudiant 4]** | 💰 compensation-service | Docker Compose et Dockerfiles |
| **Toute l'équipe** | 🔔 notification-service | Frontend, intégration, documentation |

### 🤝 Comment on travaille

- **Branches** : `main` (stable) ← `develop` (intégration) ← `feature/<service>-<sujet>`
- **Pull requests** relues par au moins un autre membre avant la fusion
- **Commits** normalisés : `feat(claim-service): …`, `fix(…)`, `docs: …`, `chore: …`
- **Suivi des tâches** : [GitHub Projects](https://github.com/<compte>/insursmart-<classe>-g<numero>/projects), une carte par tâche

---

## 📚 Documentation

| Document | Contenu |
|---|---|
| 📕 [Dossier technique](Documentation/InsurSmart_Dossier_Technique.docx) | Conception complète : analyse, découpage, données, architecture, API, interactions, planning |
| 📊 [Présentation](Documentation/Presentation/) | Support de la validation intermédiaire |
| 🖼️ [Diagrammes](Documentation/Diagrams/) | Architecture, cas d'utilisation, domaine global et par service, classes, séquence, états |
| 📸 [Captures Gateway / CB](Documentation/captures/) | Eureka (2 instances claim-service), routage `lb://`, load balancing, fallback Resilience4j |

---

<div align="center">

**InsurSmart** · ESPRIT · Module AWD (Applications Web Distribuées) · 2026-2027

<sub>Projet pédagogique : paiement simulé, aucune donnée réelle.</sub>

</div>