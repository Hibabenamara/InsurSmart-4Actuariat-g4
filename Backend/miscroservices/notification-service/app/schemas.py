"""Schemas Pydantic : ils valident les donnees ET generent la documentation Swagger."""
from datetime import datetime
from enum import Enum

from pydantic import BaseModel, Field


class HelloResponse(BaseModel):
    message: str = Field(..., examples=["hello I'm microservice notification"])


class NotificationChannel(str, Enum):
    EMAIL = "EMAIL"
    IN_APP = "IN_APP"


class NotificationCreate(BaseModel):
    """Corps de POST /api/notifications (plus tard : cree a partir des evenements RabbitMQ)."""
    userId: str = Field(..., min_length=1, examples=["abc-123"])
    type: str = Field(..., min_length=1, max_length=50, examples=["CONTRACT_ACTIVATED"])
    title: str = Field(..., min_length=1, max_length=150, examples=["Votre contrat est actif"])
    message: str = Field(..., min_length=1, examples=["Le contrat POL-2026-1A2B3C4D est actif."])
    channel: NotificationChannel = NotificationChannel.IN_APP


class Notification(NotificationCreate):
    """Notification renvoyee par l'API."""
    id: int
    read: bool
    createdAt: datetime


class UnreadCount(BaseModel):
    unread: int = Field(..., examples=[2])