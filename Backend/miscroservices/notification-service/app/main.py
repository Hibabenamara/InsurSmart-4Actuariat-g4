"""notification-service (MS5 d'InsurSmart) - point d'entree.

Lancer :  python -m app.main                       (port 8085 par defaut)
2e instance (demo load balancing) :  $env:PORT=8095; python -m app.main
EUREKA_ENABLED=false pour desactiver Eureka (tests).
"""
from contextlib import asynccontextmanager

from fastapi import FastAPI

from app.eureka import create_eureka_client, eureka_enabled, get_port
from app.routers import notifications

PORT = get_port()


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Inscription dans Eureka au demarrage, desinscription a l'arret."""
    client = None
    if eureka_enabled():
        client = create_eureka_client(PORT)
        try:
            await client.start()
            print(f"Registered in Eureka as NOTIFICATION-SERVICE (localhost:{PORT})")
        except Exception as e:
            print(f"Eureka registration failed: {e}")

    yield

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
                "Identite temporaire via les en-tetes X-User-Id et X-User-Role.",
    contact={"name": "InsurSmart 4Actuariat G4"},
    servers=[{"url": f"http://localhost:{PORT}", "description": "Local"}],
    docs_url="/swagger-ui",
    openapi_url="/v3/api-docs",
    redoc_url="/redoc",
    lifespan=lifespan,
)

app.include_router(notifications.router)


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("app.main:app", host="0.0.0.0", port=PORT, reload=True)