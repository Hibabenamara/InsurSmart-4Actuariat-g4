"""Tests de securite : 401, 403, 503 (jetons signes par la cle de test)."""
import time

import jwt
import mongomock
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient

from app import repository, security
from app.main import app
from conftest import auth

client = TestClient(app)
OTHER_KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)


def setup_function():
    repository.use_client(mongomock.MongoClient())


@pytest.mark.parametrize("method, url", [
    ("get", "/api/notifications"), ("post", "/api/notifications"),
    ("get", "/api/notifications/me"), ("get", "/api/notifications/me/unread-count"),
    ("patch", "/api/notifications/me/read-all"), ("get", "/api/notifications/1"),
    ("patch", "/api/notifications/1/read"), ("delete", "/api/notifications/1"),
])
def test_sans_jeton_401(method, url):
    assert client.request(method, url).status_code == 401


@pytest.mark.parametrize("headers", [
    auth(key=OTHER_KEY),                                  # mauvaise signature
    auth(exp=int(time.time()) - 60),                      # expire
    auth(iss="http://localhost:8180/realms/autre"),       # mauvais emetteur
    auth(sub=""),                                         # sans identite
    {"Authorization": "Bearer pas-un-jeton"},
])
def test_jeton_invalide_401(headers):
    assert client.get("/api/notifications/me", headers=headers).status_code == 401


@pytest.mark.parametrize("role", ["CLIENT", "AGENT"])
def test_routes_admin_403(role):
    headers = auth(roles=[role])
    body = {"userId": "abc-123", "type": "T", "title": "t", "message": "m"}
    assert client.get("/api/notifications", headers=headers).status_code == 403
    assert client.post("/api/notifications", headers=headers, json=body).status_code == 403


def test_proprietaire_ou_admin():
    admin = auth("admin", ["CLIENT", "ADMIN"])
    body = {"userId": "abc-123", "type": "T", "title": "t", "message": "m"}
    url = f"/api/notifications/{client.post('/api/notifications', headers=admin, json=body).json()['id']}"
    for headers in (auth("intrus"), auth("agent", ["AGENT"])):
        assert client.get(url, headers=headers).status_code == 403
        assert client.patch(f"{url}/read", headers=headers).status_code == 403
        assert client.delete(url, headers=headers).status_code == 403
    assert client.get(url, headers=admin).status_code == 200


def test_keycloak_injoignable_503(monkeypatch):
    # vrai client JWKS vers un port ferme
    monkeypatch.setattr(security, "jwks_client", jwt.PyJWKClient("http://127.0.0.1:1/certs", timeout=1))
    assert client.get("/api/notifications/me", headers={
        "Authorization": "Bearer " + jwt.encode({}, OTHER_KEY, algorithm="RS256", headers={"kid": "x"})
    }).status_code == 503
