"""notification-service (MS5 d'InsurSmart) - point d'entree.

Lancer :  python -m app.main                       (port 8085 par defaut)
2e instance (demo load balancing) :  $env:PORT=8095; python -m app.main
EUREKA_ENABLED=false pour desactiver Eureka (tests).
RABBITMQ_ENABLED=false pour desactiver le consommateur RabbitMQ (tests).
"""
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.eureka import create_eureka_client, eureka_enabled, get_port
from app.messaging.consumer import EventConsumer, rabbit_enabled
from app.routers import notifications

PORT = get_port()


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Au demarrage : inscription dans Eureka et ecoute de RabbitMQ. A l'arret : l'inverse."""
    client = None
    if eureka_enabled():
        client = create_eureka_client(PORT)
        try:
            await client.start()
            print(f"Registered in Eureka as NOTIFICATION-SERVICE (localhost:{PORT})")
        except Exception as e:
            print(f"Eureka registration failed: {e}")

    consumer = None
    if rabbit_enabled():
        consumer = EventConsumer()
        try:
            await consumer.start()
        except Exception as e:
            consumer = None
            print(f"RabbitMQ indisponible, consommateur non demarre : {e}")

    yield

    if consumer is not None:
        await consumer.stop()
        print("Consommateur RabbitMQ arrete")

    if client is not None:
        try:
            await client.stop()
            print("Deregistered from Eureka")
        except Exception:
            pass


app = FastAPI(
    title="Notification Microservice API",
    version="1.0.0",
    description="notification-service d'InsurSmart (Python / FastAPI). Notifications in-app et e-mail simule. "
                "Securise par Keycloak : envoyer un jeton Bearer (bouton Authorize). /hello est public.",
    contact={"name": "InsurSmart 4Actuariat G4"},
    servers=[{"url": "/", "description": "Via la Gateway"}],
    docs_url="/swagger-ui",
    openapi_url="/v3/api-docs",
    redoc_url="/redoc",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:4200", "http://localhost:8086"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(notifications.router)


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("app.main:app", host="0.0.0.0", port=PORT, reload=True)