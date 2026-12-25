"""Routes /api/notifications/... (stockage MongoDB via app.repository)."""
from fastapi import APIRouter, Header, HTTPException, Response, status

from app.repository import get_repo
from app.schemas import HelloResponse, Notification, NotificationCreate, UnreadCount

router = APIRouter(prefix="/api/notifications", tags=["Notifications"])


def _find(notification_id: int) -> Notification:
    n = get_repo().find_by_id(notification_id)
    if n is None:
        raise HTTPException(status_code=404, detail=f"Notification {notification_id} introuvable")
    return n


def _require_owner_or_admin(n: Notification, user_id: str, role: str) -> None:
    if role.upper() != "ADMIN" and n.userId != user_id:
        raise HTTPException(status_code=403, detail="Acces refuse : notification d'un autre utilisateur")


# ---------- /hello AVANT /{notification_id} ----------

@router.get("/hello", response_model=HelloResponse, summary="Verifier que le service repond")
def hello() -> HelloResponse:
    return HelloResponse(message="hello I'm microservice notification")


# ---------- routes "me" (utilisateur connecte, via X-User-Id) ----------

@router.get("/me", response_model=list[Notification], summary="Mes notifications")
def my_notifications(x_user_id: str = Header(...), unread: bool | None = None) -> list[Notification]:
    return get_repo().find_by_user(x_user_id, unread)


@router.get("/me/unread-count", response_model=UnreadCount, summary="Nombre de notifications non lues")
def unread_count(x_user_id: str = Header(...)) -> UnreadCount:
    return UnreadCount(unread=get_repo().count_unread(x_user_id))


@router.patch("/me/read-all", status_code=204, summary="Tout marquer comme lu")
def read_all(x_user_id: str = Header(...)) -> Response:
    get_repo().mark_all_read(x_user_id)
    return Response(status_code=204)


# ---------- CRUD ----------

@router.get("", response_model=list[Notification], summary="Toutes les notifications (ADMIN)")
def find_all(type: str | None = None, x_user_role: str = Header("CLIENT")) -> list[Notification]:
    if x_user_role.upper() != "ADMIN":
        raise HTTPException(status_code=403, detail="Operation reservee a ADMIN")
    return get_repo().find_all(type)


@router.get("/{notification_id}", response_model=Notification, summary="Detail d'une notification")
def find_by_id(notification_id: int, x_user_id: str = Header(...),
               x_user_role: str = Header("CLIENT")) -> Notification:
    n = _find(notification_id)
    _require_owner_or_admin(n, x_user_id, x_user_role)
    return n


@router.post("", response_model=Notification, status_code=status.HTTP_201_CREATED,
             summary="Creer une notification (test ; normalement via RabbitMQ)")
def create(body: NotificationCreate) -> Notification:
    return get_repo().create(body)


@router.patch("/{notification_id}/read", response_model=Notification, summary="Marquer comme lue")
def mark_read(notification_id: int, x_user_id: str = Header(...),
              x_user_role: str = Header("CLIENT")) -> Notification:
    n = _find(notification_id)
    _require_owner_or_admin(n, x_user_id, x_user_role)
    return get_repo().mark_read(notification_id)


@router.delete("/{notification_id}", status_code=204, summary="Supprimer une notification")
def delete(notification_id: int, x_user_id: str = Header(...),
           x_user_role: str = Header("CLIENT")) -> Response:
    n = _find(notification_id)
    _require_owner_or_admin(n, x_user_id, x_user_role)
    get_repo().delete(notification_id)
    return Response(status_code=204)