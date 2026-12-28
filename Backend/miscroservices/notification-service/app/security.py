"""Securite Keycloak (realm insursmart) : equivalent du SecurityConfig / CurrentUser de contract-service.

KEYCLOAK_ISSUER_URI  : emetteur attendu dans le jeton (claim "iss").
KEYCLOAK_JWK_SET_URI : adresse des cles publiques (dans Docker : http://keycloak:8180/...).
"""
import os
from dataclasses import dataclass

import jwt
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

ISSUER = os.getenv("KEYCLOAK_ISSUER_URI", "http://localhost:8180/realms/insursmart")
JWK_SET_URI = os.getenv("KEYCLOAK_JWK_SET_URI", f"{ISSUER}/protocol/openid-connect/certs")

# Le client garde les cles en cache : Keycloak n'est pas appele a chaque requete
jwks_client = jwt.PyJWKClient(JWK_SET_URI, timeout=5)

# auto_error=False : on renvoie nous-memes le 401. Ajoute le bouton Authorize dans Swagger.
bearer = HTTPBearer(auto_error=False, description="Jeton d'acces Keycloak (sans le mot Bearer)")


@dataclass(frozen=True)
class CurrentUser:
    id: str    # claim "sub"
    role: str  # ADMIN, AGENT ou CLIENT

    @property
    def is_admin(self) -> bool:
        return self.role == "ADMIN"


def _unauthorized() -> HTTPException:
    return HTTPException(status_code=401, detail="Jeton absent ou invalide",
                         headers={"WWW-Authenticate": "Bearer"})


def _role(claims: dict) -> str:
    """ADMIN l'emporte sur AGENT, sinon CLIENT."""
    realm_access = claims.get("realm_access")
    roles = realm_access.get("roles") if isinstance(realm_access, dict) else None
    if not isinstance(roles, list):
        return "CLIENT"
    return next((r for r in ("ADMIN", "AGENT") if r in roles), "CLIENT")


def current_user(credentials: HTTPAuthorizationCredentials | None = Depends(bearer)) -> CurrentUser:
    """Verifie le jeton et renvoie l'utilisateur. 401 si invalide, 503 si Keycloak est injoignable."""
    if credentials is None:
        raise _unauthorized()
    token = credentials.credentials
    try:
        key = jwks_client.get_signing_key_from_jwt(token)
        claims = jwt.decode(token, key.key, algorithms=["RS256"], issuer=ISSUER,
                            options={"require": ["exp", "iss", "sub"], "verify_aud": False})
    except jwt.PyJWKClientConnectionError:
        raise HTTPException(status_code=503, detail="Keycloak injoignable")
    except jwt.PyJWTError:
        raise _unauthorized()
    if not claims["sub"]:
        raise _unauthorized()
    return CurrentUser(id=claims["sub"], role=_role(claims))


def require_admin(user: CurrentUser = Depends(current_user)) -> CurrentUser:
    if not user.is_admin:
        raise HTTPException(status_code=403, detail="Operation reservee a ADMIN")
    return user
