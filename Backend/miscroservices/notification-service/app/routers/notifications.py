"""Routes /api/notifications/..."""
from fastapi import APIRouter

from app.schemas import HelloResponse

router = APIRouter(prefix="/api/notifications", tags=["Notifications"])


@router.get("/hello", response_model=HelloResponse, summary="Verifier que le service repond")
def hello() -> HelloResponse:
    return HelloResponse(message="hello I'm microservice notification")
