"""Routes /api/notifications/... (stockage en memoire pour l'instant, MongoDB au sprint S7)."""
from datetime import datetime, timezone

from fastapi import APIRouter, Header, HTTPException, Response, status

from app.schemas import HelloResponse, Notification, NotificationCreate, UnreadCount

router = APIRouter(prefix="/api/notifications", tags=["Notifications"])

# Stockage en memoire (pas de base pour l'instant, comme le TODO du corrige)
notifications: list[Notification] = []
_next_id = 1


def _find(notification_id: int) -> Notification:
    for n in notifications:
        if n.id == notification_id:
            return n
    raise HTTPException(status_code=404, detail=f"Notification {notification_id} introuvable")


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
    mine = [n for n in notifications if n.userId == x_user_id]
    if unread is not None:
        mine = [n for n in mine if n.read != unread]
    return sorted(mine, key=lambda n: n.createdAt, reverse=True)


@router.get("/me/unread-count", response_model=UnreadCount, summary="Nombre de notifications non lues")
def unread_count(x_user_id: str = Header(...)) -> UnreadCount:
    return UnreadCount(unread=sum(1 for n in notifications if n.userId == x_user_id and not n.read))


@router.patch("/me/read-all", status_code=204, summary="Tout marquer comme lu")
def read_all(x_user_id: str = Header(...)) -> Response:
    for i, n in enumerate(notifications):
        if n.userId == x_user_id and not n.read:
            notifications[i] = n.model_copy(update={"read": True})
    return Response(status_code=204)


# ---------- CRUD ----------

@router.get("", response_model=list[Notification], summary="Toutes les notifications (ADMIN)")
def find_all(type: str | None = None, x_user_role: str = Header("CLIENT")) -> list[Notification]:
    if x_user_role.upper() != "ADMIN":
        raise HTTPException(status_code=403, detail="Operation reservee a ADMIN")
    return [n for n in notifications if type is None or n.type == type]


@router.get("/{notification_id}", response_model=Notification, summary="Detail d'une notification")
def find_by_id(notification_id: int, x_user_id: str = Header(...),
               x_user_role: str = Header("CLIENT")) -> Notification:
    n = _find(notification_id)
    _require_owner_or_admin(n, x_user_id, x_user_role)
    return n


@router.post("", response_model=Notification, status_code=status.HTTP_201_CREATED,
             summary="Creer une notification (test ; plus tard via RabbitMQ)")
def create(body: NotificationCreate) -> Notification:
    global _next_id
    n = Notification(**body.model_dump(), id=_next_id, read=False, createdAt=datetime.now(timezone.utc))
    _next_id += 1
    notifications.append(n)
    return n


@router.patch("/{notification_id}/read", response_model=Notification, summary="Marquer comme lue")
def mark_read(notification_id: int, x_user_id: str = Header(...),
              x_user_role: str = Header("CLIENT")) -> Notification:
    n = _find(notification_id)
    _require_owner_or_admin(n, x_user_id, x_user_role)
    updated = n.model_copy(update={"read": True})
    notifications[notifications.index(n)] = updated
    return updated


@router.delete("/{notification_id}", status_code=204, summary="Supprimer une notification")
def delete(notification_id: int, x_user_id: str = Header(...),
           x_user_role: str = Header("CLIENT")) -> Response:
    n = _find(notification_id)
    _require_owner_or_admin(n, x_user_id, x_user_role)
    notifications.remove(n)
    return Response(status_code=204)