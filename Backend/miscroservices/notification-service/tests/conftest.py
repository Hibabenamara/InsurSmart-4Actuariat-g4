"""Securite de test : une cle RSA locale remplace Keycloak (aucun appel reseau)."""
import os
import time
from types import SimpleNamespace

os.environ["EUREKA_ENABLED"] = "false"
os.environ["RABBITMQ_ENABLED"] = "false"

import jwt  # noqa: E402
import pytest  # noqa: E402
from cryptography.hazmat.primitives.asymmetric import rsa  # noqa: E402

from app import security  # noqa: E402

PRIVATE_KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)


class FakeJwksClient:
    """Renvoie la cle publique de test a la place du JWKS de Keycloak."""

    def get_signing_key_from_jwt(self, token):
        jwt.get_unverified_header(token)  # un jeton mal forme echoue comme avec le vrai client
        return SimpleNamespace(key=PRIVATE_KEY.public_key())


@pytest.fixture(autouse=True)
def fake_jwks(monkeypatch):
    monkeypatch.setattr(security, "jwks_client", FakeJwksClient())


def auth(sub="abc-123", roles=("CLIENT",), key=PRIVATE_KEY, **claims):
    """En-tete Authorization avec un jeton signe."""
    payload = {"sub": sub, "iss": security.ISSUER, "exp": int(time.time()) + 300,
               "realm_access": {"roles": list(roles)}, **claims}
    return {"Authorization": f"Bearer {jwt.encode(payload, key, algorithm='RS256')}"}
