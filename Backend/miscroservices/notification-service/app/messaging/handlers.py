"""Transforme un evenement RabbitMQ InsurSmart en notification pour le client.

Format commun d'un evenement (README) :
{ "eventId": "...", "eventType": "contract.activated", "occurredAt": "...",
  "producer": "contract-service", "payload": { "userId": "...", ... } }
"""
from app.routers import notifications as store
from app.schemas import Notification, NotificationCreate

# eventId deja traites : un message livre deux fois ne cree qu'une seule notification (idempotence)
processed_event_ids: set[str] = set()


def build_notification(event: dict) -> NotificationCreate | None:
    """Choisit le texte de la notification selon le type d'evenement. None = evenement ignore."""
    event_type = event.get("eventType")
    payload = event.get("payload") or {}
    user_id = payload.get("userId")
    if not user_id:
        return None

    # ---------- contract-service ----------
    if event_type == "subscription.requested":
        return NotificationCreate(
            userId=user_id,
            type="SUBSCRIPTION_REQUESTED",
            title="Demande de souscription reçue",
            message=f"Votre demande n° {payload.get('subscriptionId')} ({payload.get('insuranceType')}) "
                    f"a bien été enregistrée. Un agent va l'examiner.",
        )
    if event_type == "contract.activated":
        return NotificationCreate(
            userId=user_id,
            type="CONTRACT_ACTIVATED",
            title="Votre contrat est actif",
            message=f"Le contrat {payload.get('policyNumber')} est maintenant en vigueur.",
        )

    # Les autres membres ajoutent ici leurs evenements (client.*, claim.*, compensation.*)
    return None


def handle_event(event: dict) -> Notification | None:
    """Traite un evenement une seule fois et enregistre la notification."""
    event_id = event.get("eventId")
    if event_id and event_id in processed_event_ids:
        print(f"Evenement {event_id} deja traite : ignore (idempotence)")
        return None

    body = build_notification(event)
    if body is None:
        print(f"Evenement {event.get('eventType')} ignore (pas de notification prevue)")
        return None

    notification = store.create(body)
    if event_id:
        processed_event_ids.add(event_id)
    print(f"Notification #{notification.id} creee pour {notification.userId} : {notification.title}")
    return notification
