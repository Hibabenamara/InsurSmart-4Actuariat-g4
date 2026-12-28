"""Routes /api/notifications/... (stockage MongoDB via app.repository)."""
from fastapi import APIRouter, Depends, HTTPException, Response, status

from app.repository import get_repo
from app.schemas import HelloResponse, Notification, NotificationCreate, UnreadCount
from app.security import CurrentUser, current_user, require_admin

router = APIRouter(prefix="/api/notifications", tags=["Notifications"])


def _find(notification_id: int) -> Notification:
    n = get_repo().find_by_id(notification_id)
    if n is None:
        raise HTTPException(status_code=404, detail=f"Notification {notification_id} introuvable")
    return n


def _require_owner_or_admin(n: Notification, user: CurrentUser) -> None:
    if not user.is_admin and n.userId != user.id:
        raise HTTPException(status_code=403, detail="Acces refuse : notification d'un autre utilisateur")


# ---------- /hello AVANT /{notification_id} ----------

@router.get("/hello", response_model=HelloResponse, summary="Verifier que le service repond")
def hello() -> HelloResponse:
    return HelloResponse(message="hello I'm microservice notification")


# ---------- routes "me" (utilisateur du jeton Keycloak) ----------

@router.get("/me", response_model=list[Notification], summary="Mes notifications")
def my_notifications(unread: bool | None = None, user: CurrentUser = Depends(current_user)) -> list[Notification]:
    return get_repo().find_by_user(user.id, unread)


@router.get("/me/unread-count", response_model=UnreadCount, summary="Nombre de notifications non lues")
def unread_count(user: CurrentUser = Depends(current_user)) -> UnreadCount:
    return UnreadCount(unread=get_repo().count_unread(user.id))


@router.patch("/me/read-all", status_code=204, summary="Tout marquer comme lu")
def read_all(user: CurrentUser = Depends(current_user)) -> Response:
    get_repo().mark_all_read(user.id)
    return Response(status_code=204)


# ---------- CRUD ----------

@router.get("", response_model=list[Notification], summary="Toutes les notifications (ADMIN)",
            dependencies=[Depends(require_admin)])
def find_all(type: str | None = None) -> list[Notification]:
    return get_repo().find_all(type)


@router.get("/{notification_id}", response_model=Notification, summary="Detail d'une notification")
def find_by_id(notification_id: int, user: CurrentUser = Depends(current_user)) -> Notification:
    n = _find(notification_id)
    _require_owner_or_admin(n, user)
    return n


@router.post("", response_model=Notification, status_code=status.HTTP_201_CREATED,
             summary="Creer une notification (ADMIN, test ; normalement via RabbitMQ)",
             dependencies=[Depends(require_admin)])
def create(body: NotificationCreate) -> Notification:
    return get_repo().create(body)


@router.patch("/{notification_id}/read", response_model=Notification, summary="Marquer comme lue")
def mark_read(notification_id: int, user: CurrentUser = Depends(current_user)) -> Notification:
    n = _find(notification_id)
    _require_owner_or_admin(n, user)
    return get_repo().mark_read(notification_id)


@router.delete("/{notification_id}", status_code=204, summary="Supprimer une notification")
def delete(notification_id: int, user: CurrentUser = Depends(current_user)) -> Response:
    n = _find(notification_id)
    _require_owner_or_admin(n, user)
    get_repo().delete(notification_id)
    return Response(status_code=204)