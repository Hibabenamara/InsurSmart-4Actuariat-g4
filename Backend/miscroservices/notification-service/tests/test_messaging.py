"""Tests du traitement des evenements RabbitMQ (sans RabbitMQ : on appelle directement handle_event)."""
import os

os.environ["EUREKA_ENABLED"] = "false"
os.environ["RABBITMQ_ENABLED"] = "false"

import mongomock  # noqa: E402

from app import repository  # noqa: E402
from app.messaging import handlers  # noqa: E402


def setup_function():
    """Base MongoDB simulee (mongomock), vide avant chaque test."""
    repository.use_client(mongomock.MongoClient())


def count() -> int:
    return len(repository.get_repo().find_all())


def event(event_type="contract.activated", event_id="evt-1", **payload):
    return {"eventId": event_id, "eventType": event_type, "occurredAt": "2026-12-25T18:00:00Z",
            "producer": "contract-service",
            "payload": {"userId": "abc-123", "policyNumber": "POL-2026-B927241F", **payload}}


def test_contract_activated_cree_une_notification():
    n = handlers.handle_event(event())
    assert n is not None
    assert n.type == "CONTRACT_ACTIVATED"
    assert "POL-2026-B927241F" in n.message
    assert count() == 1


def test_subscription_requested():
    n = handlers.handle_event(event("subscription.requested", subscriptionId=14, insuranceType="Assurance Auto"))
    assert n.type == "SUBSCRIPTION_REQUESTED"
    assert "14" in n.message and "Assurance Auto" in n.message


def test_meme_event_id_deux_fois_une_seule_notification():
    handlers.handle_event(event())
    handlers.handle_event(event())
    assert count() == 1


def test_evenement_inconnu_ignore():
    assert handlers.handle_event(event("claim.unknown")) is None
    assert count() == 0


def test_idempotence_survit_au_redemarrage():
    """Meme base, nouveau repository (= service redemarre) : l'evenement deja traite reste ignore."""
    client = mongomock.MongoClient()
    repository.use_client(client)
    handlers.handle_event(event())
    repository.use_client(client)
    assert handlers.handle_event(event()) is None
    assert count() == 1


def test_claim_created():
    e = {"eventId": "evt-c1", "eventType": "claim.created", "producer": "claim-service",
         "payload": {"claimId": 42, "userId": "abc-123", "contractId": 7, "estimatedDamage": 1800, "status": "PENDING"}}
    n = handlers.handle_event(e)
    assert n is not None
    assert n.type == "CLAIM_CREATED"
    assert "42" in n.message and "7" in n.message and "1800" in n.message


def test_claim_approved():
    e = {"eventId": "evt-c2", "eventType": "claim.approved", "producer": "claim-service",
         "payload": {"claimId": 42, "userId": "abc-123", "contractId": 7, "estimatedDamage": 1800, "status": "APPROVED"}}
    n = handlers.handle_event(e)
    assert n is not None
    assert n.type == "CLAIM_APPROVED"
    assert "42" in n.message


def test_claim_rejected():
    e = {"eventId": "evt-c3", "eventType": "claim.rejected", "producer": "claim-service",
         "payload": {"claimId": 42, "userId": "abc-123", "contractId": 7, "estimatedDamage": 1800, "status": "REJECTED"}}
    n = handlers.handle_event(e)
    assert n is not None
    assert n.type == "CLAIM_REJECTED"
    assert "42" in n.message