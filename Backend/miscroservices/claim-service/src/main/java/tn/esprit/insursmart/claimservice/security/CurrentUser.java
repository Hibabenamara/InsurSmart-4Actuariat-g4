package tn.esprit.insursmart.claimservice.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import tn.esprit.insursmart.claimservice.exception.ForbiddenOperationException;

/** Identite et role issus du JWT, a la place des anciens en-tetes X-User-Id / X-User-Role. */
@Component
public class CurrentUser {

    public String id() {
        return jwt().getSubject();
    }

    /** ADMIN l'emporte sur AGENT, sinon CLIENT. */
    public String role() {
        Authentication auth = authentication();
        if (has(auth, "ROLE_ADMIN")) {
            return "ADMIN";
        }
        if (has(auth, "ROLE_AGENT")) {
            return "AGENT";
        }
        return "CLIENT";
    }

    private Jwt jwt() {
        Authentication auth = authentication();
        if (auth.getPrincipal() instanceof Jwt jwt && jwt.getSubject() != null && !jwt.getSubject().isBlank()) {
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
            if (authority.equals(granted.getAuthority())) {
                return true;
            }
        }
        return false;
    }
}
