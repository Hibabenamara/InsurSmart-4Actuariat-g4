package tn.esprit.contratservice.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import tn.esprit.contratservice.exception.ForbiddenOperationException;

/** Identite et role lus dans le JWT Keycloak (remplace les en-tetes X-User-Id / X-User-Role). */
@Component
public class CurrentUser {

    /** Identifiant Keycloak de l'utilisateur (claim "sub"). */
    public String id() {
        return jwt().getSubject();
    }

    /** ADMIN l'emporte sur AGENT, sinon CLIENT. */
    public String role() {
        Authentication auth = authentication();
        if (has(auth, "ROLE_ADMIN")) return Roles.ADMIN;
        if (has(auth, "ROLE_AGENT")) return Roles.AGENT;
        return Roles.CLIENT;
    }

    private Jwt jwt() {
        if (authentication().getPrincipal() instanceof Jwt jwt
                && jwt.getSubject() != null && !jwt.getSubject().isBlank()) {
            return jwt;
        }
        throw new ForbiddenOperationException("Jeton sans identifiant (sub)");
    }

    private static Authentication authentication() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            throw new ForbiddenOperationException("Jeton absent ou invalide");
        }
        return auth;
    }

    private static boolean has(Authentication auth, String authority) {
        for (GrantedAuthority granted : auth.getAuthorities()) {
            if (authority.equals(granted.getAuthority())) return true;
        }
        return false;
    }
}