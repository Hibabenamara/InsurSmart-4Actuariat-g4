"""Tests du traitement des evenements RabbitMQ (sans RabbitMQ : on appelle directement handle_event)."""
import os

os.environ["EUREKA_ENABLED"] = "false"
os.environ["RABBITMQ_ENABLED"] = "false"

from app.messaging import handlers  # noqa: E402
from app.routers import notifications as store  # noqa: E402


def setup_function():
    store.notifications.clear()
    handlers.processed_event_ids.clear()


def event(event_type="contract.activated", event_id="evt-1", **payload):
    return {"eventId": event_id, "eventType": event_type, "occurredAt": "2026-12-25T18:00:00Z",
            "producer": "contract-service",
            "payload": {"userId": "abc-123", "policyNumber": "POL-2026-B927241F", **payload}}


def test_contract_activated_cree_une_notification():
    n = handlers.handle_event(event())
    assert n is not None
    assert n.type == "CONTRACT_ACTIVATED"
    assert "POL-2026-B927241F" in n.message
    assert len(store.notifications) == 1


def test_subscription_requested():
    n = handlers.handle_event(event("subscription.requested", subscriptionId=14, insuranceType="Assurance Auto"))
    assert n.type == "SUBSCRIPTION_REQUESTED"
    assert "14" in n.message and "Assurance Auto" in n.message


def test_meme_event_id_deux_fois_une_seule_notification():
    handlers.handle_event(event())
    handlers.handle_event(event())
    assert len(store.notifications) == 1


def test_evenement_inconnu_ignore():
    assert handlers.handle_event(event("claim.unknown")) is None
    assert store.notifications == []