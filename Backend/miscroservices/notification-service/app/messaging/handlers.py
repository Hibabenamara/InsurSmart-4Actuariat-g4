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

    # ---------- claim-service ----------
    if event_type == "claim.created":
        return NotificationCreate(
            userId=user_id,
            type="CLAIM_CREATED",
            title="Sinistre déclaré",
            message=f"Votre sinistre n° {payload.get('claimId')} (contrat #{payload.get('contractId')}, "
                    f"estimation : {payload.get('estimatedDamage')} DT) a bien été enregistré.",
        )
    if event_type == "claim.approved":
        return NotificationCreate(
            userId=user_id,
            type="CLAIM_APPROVED",
            title="Sinistre approuvé",
            message=f"Votre sinistre n° {payload.get('claimId')} a été approuvé. "
                    f"Le calcul de votre indemnisation est en cours.",
        )
    if event_type == "claim.rejected":
        return NotificationCreate(
            userId=user_id,
            type="CLAIM_REJECTED",
            title="Sinistre refusé",
            message=f"Votre sinistre n° {payload.get('claimId')} a été refusé. "
                    f"Consultez votre dossier pour connaître le motif.",
        )

    # Les autres membres ajoutent ici leurs evenements (client.*, compensation.*)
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