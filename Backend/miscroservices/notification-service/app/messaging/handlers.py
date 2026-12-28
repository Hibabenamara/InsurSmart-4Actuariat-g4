"""Transforme un evenement RabbitMQ InsurSmart en notification pour le client.

Format commun d'un evenement (README) :
{ "eventId": "...", "eventType": "contract.activated", "occurredAt": "...",
  "producer": "contract-service", "payload": { "userId": "...", ... } }
"""
from app.repository import get_repo
from app.schemas import Notification, NotificationCreate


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
    """Traite un evenement une seule fois et enregistre la notification dans MongoDB."""
    body = build_notification(event)
    if body is None:
        print(f"Evenement {event.get('eventType')} ignore (pas de notification prevue)")
        return None

    # idempotence : l'eventId est enregistre dans processed_events (_id unique), meme apres un redemarrage
    event_id = event.get("eventId")
    if event_id and not get_repo().mark_event_processed(event_id):
        print(f"Evenement {event_id} deja traite : ignore (idempotence)")
        return None

    try:
        notification = get_repo().create(body)
    except Exception:
        # echec d'ecriture (MongoDB arrete) : on oublie l'eventId pour que le message soit retraite
        if event_id:
            get_repo().forget_event(event_id)
        raise
    print(f"Notification #{notification.id} creee pour {notification.userId} : {notification.title}")
    return notification