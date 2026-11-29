# 🐳 InsurSmart avec Docker Compose

Tout l'environnement démarre avec une seule commande, sans MySQL, RabbitMQ ni Java installés sur la machine.

## Prérequis

- Docker Desktop (ou Docker Engine + Compose v2), **8 Go de RAM** alloués à Docker conseillés.
- Rien d'autre : Maven et le JDK sont dans les images de build.

## Démarrer

```bash
docker compose up --build -d     # 1er lancement : quelques minutes (téléchargement des dépendances Maven)
docker compose ps                # état des conteneurs
docker compose logs -f compensation-service
docker compose down              # arrêter (les données sont conservées dans les volumes)
docker compose down -v           # arrêter ET effacer les bases et RabbitMQ
```

Après un changement de code dans un service : `docker compose up --build -d <service>`.

## Ce qui tourne

| Conteneur | Image / build | Accès depuis la machine |
|---|---|---|
| `gateway` | `Backend/gateway` | **http://localhost:8080** (point d'entrée unique) |
| `discovery` (Eureka) | `Backend/discovery` | http://localhost:8761 |
| `rabbitmq` | `rabbitmq:3.13-management` | console http://localhost:15672 · AMQP `localhost:5672` |
| `client-service` | `Backend/miscroservices/client-service` | privé (H2 embarquée) |
| `contract-service` | `Backend/miscroservices/contrat-service` | privé → `mysql-contract` |
| `claim-service` | `Backend/miscroservices/claim-service` | privé → `mysql-claim`, pièces jointes dans le volume `claim-uploads` |
| `compensation-service` | `Backend/miscroservices/compensation-service` | privé → `mysql-compensation`, RabbitMQ |
| `mysql-contract` · `mysql-claim` · `mysql-compensation` | `mysql:8.0` (une instance par base ; 8.4 plante sur certaines machines) | privé |

Tout est sur le réseau privé `insursmart-net`, comme dans le dossier : seuls la Gateway, le tableau de bord Eureka et la console RabbitMQ sont publiés (Eureka et RabbitMQ uniquement sur `127.0.0.1`).

Identifiants par défaut : MySQL `root` / `insursmart`, RabbitMQ `insursmart` / `insursmart`.
Pour les changer : `cp .env.example .env` puis modifier `.env` (jamais versionné).

## Appeler un microservice directement (développement)

```bash
docker compose -f docker-compose.yml -f docker-compose.debug.yml up --build -d
```

publie en plus client `8081`, contract `8082`, claim `8083` et compensation `8084` sur `127.0.0.1`
(ex. Swagger : http://localhost:8084/swagger-ui.html).

## Lancer un service dans l'IDE et le reste dans Docker

Les services gardent leur configuration locale (`localhost`) : on peut arrêter un conteneur
(`docker compose stop compensation-service`) et lancer le service depuis IntelliJ.
Il retrouve RabbitMQ sur `localhost:5672` (identifiants `insursmart`, à passer avec
`SPRING_RABBITMQ_USERNAME` / `SPRING_RABBITMQ_PASSWORD`) et Eureka sur `localhost:8761`.
Les bases MySQL des conteneurs ne sont pas publiées : en local, chaque service utilise MySQL (XAMPP / WAMP) sur `3306`.

## Comment c'est construit

- **Un Dockerfile par service Spring** (identique partout) : build Maven dans `maven:3.9-eclipse-temurin-17`,
  puis image finale `eclipse-temurin:17-jre` avec le seul jar, exécuté par un utilisateur non-root.
  Le cache Maven est partagé entre les builds (BuildKit).
- **Aucun fichier `application.properties` n'est modifié pour Docker** : les valeurs propres à Docker sont passées
  par variables d'environnement dans `docker-compose.yml` (URL des bases, hôte et compte RabbitMQ).
  L'URL d'Eureka passe par `SPRING_APPLICATION_JSON` pour garder la clé exacte `defaultZone`.
- **Ordre de démarrage** : chaque service attend que sa base MySQL (et RabbitMQ si besoin) soit *healthy* ;
  les clients Eureka se réenregistrent seuls si `discovery` démarre après eux. `restart: on-failure` relance un service
  qui n'a pas réussi à démarrer.

## Pas encore dans le Compose

Ces composants n'existent pas encore dans le dépôt ; leur place est réservée dans `docker-compose.yml` :
`notification-service` (python:3.12-slim + uvicorn, MongoDB), `keycloak` (realm JSON), `config-server`, `frontend` (nginx).
