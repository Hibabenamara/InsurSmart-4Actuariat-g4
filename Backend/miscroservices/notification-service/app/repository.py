"""Acces a MongoDB (base notification_db) : remplace la liste en memoire.

Collections :
- notifications    : les notifications (id entier lisible, comme avant)
- counters         : compteur pour generer l'id suivant
- processed_events : eventId deja traites (idempotence, survit au redemarrage)

MONGODB_URL pour changer l'adresse (Docker : mongodb://mongodb:27017).
"""
import os
from datetime import datetime, timezone

from pymongo import MongoClient, ReturnDocument
from pymongo.errors import DuplicateKeyError

from app.schemas import Notification, NotificationCreate

DB_NAME = os.getenv("MONGODB_DB", "notification_db")


def mongo_url() -> str:
    return os.getenv("MONGODB_URL", "mongodb://localhost:27017")


class NotificationRepository:
    def __init__(self, client=None) -> None:
        # MongoClient ne se connecte qu'a la premiere requete : le service demarre meme si MongoDB est arrete
        self.client = client or MongoClient(mongo_url(), serverSelectionTimeoutMS=3000)
        db = self.client[DB_NAME]
        self.notifications = db["notifications"]
        self.counters = db["counters"]
        self.processed = db["processed_events"]

    # ---------- outils ----------
    def _next_id(self) -> int:
        counter = self.counters.find_one_and_update(
            {"_id": "notifications"}, {"$inc": {"seq": 1}},
            upsert=True, return_document=ReturnDocument.AFTER)
        return counter["seq"]

    @staticmethod
    def _to_model(doc: dict) -> Notification:
        doc = dict(doc)
        doc["id"] = doc.pop("_id")
        return Notification(**doc)

    # ---------- notifications ----------
    def create(self, body: NotificationCreate) -> Notification:
        doc = {"_id": self._next_id(), **body.model_dump(mode="json"),
               "read": False, "createdAt": datetime.now(timezone.utc)}
        self.notifications.insert_one(doc)
        return self._to_model(doc)

    def find_by_id(self, notification_id: int) -> Notification | None:
        doc = self.notifications.find_one({"_id": notification_id})
        return self._to_model(doc) if doc else None

    def find_by_user(self, user_id: str, unread: bool | None = None) -> list[Notification]:
        query: dict = {"userId": user_id}
        if unread is not None:
            query["read"] = not unread
        return [self._to_model(d) for d in self.notifications.find(query).sort("createdAt", -1)]

    def find_all(self, type_: str | None = None) -> list[Notification]:
        query = {"type": type_} if type_ else {}
        return [self._to_model(d) for d in self.notifications.find(query).sort("createdAt", -1)]

    def count_unread(self, user_id: str) -> int:
        return self.notifications.count_documents({"userId": user_id, "read": False})

    def mark_read(self, notification_id: int) -> Notification | None:
        doc = self.notifications.find_one_and_update(
            {"_id": notification_id}, {"$set": {"read": True}}, return_document=ReturnDocument.AFTER)
        return self._to_model(doc) if doc else None

    def mark_all_read(self, user_id: str) -> None:
        self.notifications.update_many({"userId": user_id, "read": False}, {"$set": {"read": True}})

    def delete(self, notification_id: int) -> None:
        self.notifications.delete_one({"_id": notification_id})

    # ---------- idempotence des evenements RabbitMQ ----------
    def mark_event_processed(self, event_id: str) -> bool:
        """True si l'evenement est nouveau, False s'il a deja ete traite (_id unique)."""
        try:
            self.processed.insert_one({"_id": event_id, "processedAt": datetime.now(timezone.utc)})
            return True
        except DuplicateKeyError:
            return False

    def forget_event(self, event_id: str) -> None:
        """Annule mark_event_processed (si la notification n'a pas pu etre enregistree)."""
        self.processed.delete_one({"_id": event_id})

    def clear(self) -> None:
        """Vide la base (tests)."""
        self.notifications.delete_many({})
        self.counters.delete_many({})
        self.processed.delete_many({})


_repo: NotificationRepository | None = None


def get_repo() -> NotificationRepository:
    global _repo
    if _repo is None:
        _repo = NotificationRepository()
    return _repo


def use_client(client) -> None:
    """Remplace la connexion MongoDB (tests : mongomock)."""
    global _repo
    _repo = NotificationRepository(client)