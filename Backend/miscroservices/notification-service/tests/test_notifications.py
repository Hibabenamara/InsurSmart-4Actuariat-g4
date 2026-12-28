"""Lancer : pytest   (Eureka desactive pendant les tests)"""
import os

os.environ["EUREKA_ENABLED"] = "false"
os.environ["RABBITMQ_ENABLED"] = "false"

import mongomock  # noqa: E402
from fastapi.testclient import TestClient  # noqa: E402

from app import repository  # noqa: E402
from app.main import app  # noqa: E402
from conftest import auth  # noqa: E402

client = TestClient(app)


def setup_function():
    """Base MongoDB simulee (mongomock), vide avant chaque test."""
    repository.use_client(mongomock.MongoClient())


def create(user="abc-123", type_="CONTRACT_ACTIVATED"):
    res = client.post("/api/notifications", headers=auth("admin", ["ADMIN"]), json={
        "userId": user, "type": type_, "title": "Contrat actif", "message": "Votre contrat est actif"})
    assert res.status_code == 201
    return res.json()


def test_hello():
    res = client.get("/api/notifications/hello")
    assert res.status_code == 200
    assert res.json() == {"message": "hello I'm microservice notification"}


def test_create_and_list_mine():
    n = create()
    create(user="autre")
    assert n["read"] is False and n["channel"] == "IN_APP"
    mine = client.get("/api/notifications/me", headers=auth()).json()
    assert len(mine) == 1 and mine[0]["id"] == n["id"]


def test_unread_count_read_and_read_all():
    a, b = create(), create()
    assert client.get("/api/notifications/me/unread-count", headers=auth()).json() == {"unread": 2}
    assert client.patch(f"/api/notifications/{a['id']}/read", headers=auth()).json()["read"] is True
    assert client.get("/api/notifications/me/unread-count", headers=auth()).json() == {"unread": 1}
    assert client.patch("/api/notifications/me/read-all", headers=auth()).status_code == 204
    assert client.get("/api/notifications/me?unread=true", headers=auth()).json() == []


def test_owner_checks_and_delete():
    n = create()
    assert client.get(f"/api/notifications/{n['id']}", headers=auth("intrus")).status_code == 403
    assert client.delete(f"/api/notifications/{n['id']}", headers=auth()).status_code == 204
    assert client.get(f"/api/notifications/{n['id']}", headers=auth()).status_code == 404


def test_admin_list_and_filter():
    create(type_="CLAIM_CREATED")
    create(type_="CONTRACT_ACTIVATED")
    assert client.get("/api/notifications", headers=auth()).status_code == 403
    admin = auth("admin", ["ADMIN"])
    assert len(client.get("/api/notifications", headers=admin).json()) == 2
    assert len(client.get("/api/notifications?type=CLAIM_CREATED", headers=admin).json()) == 1


def test_validation_422():
    assert client.post("/api/notifications", headers=auth(roles=["ADMIN"]),
                       json={"userId": "abc-123"}).status_code == 422


def test_swagger_exposed():
    spec = client.get("/v3/api-docs").json()
    assert spec["info"]["title"] == "Notification Microservice API"
    assert "/api/notifications/me" in spec["paths"]
    assert client.get("/swagger-ui").status_code == 200
