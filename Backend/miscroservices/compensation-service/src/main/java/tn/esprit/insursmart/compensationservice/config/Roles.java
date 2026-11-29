package tn.esprit.insursmart.compensationservice.config;

import tn.esprit.insursmart.compensationservice.exception.ForbiddenException;

import java.util.Arrays;

/**
 * Identite et roles, meme convention que contract-service et claim-service :
 * en attendant Keycloak (S8), l'appelant est identifie par les en-tetes X-User-Id / X-User-Role.
 * En S8 : userId = claim "sub" du JWT, role = realm role.
 */
public final class Roles {

    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_ROLE_HEADER = "X-User-Role";

    public static final String CLIENT = "CLIENT";
    public static final String AGENT = "AGENT";
    public static final String ADMIN = "ADMIN";

    private Roles() {
    }

    public static boolean isStaff(String role) {
        return AGENT.equalsIgnoreCase(role) || ADMIN.equalsIgnoreCase(role);
    }

    /** 403 si le role ne fait pas partie des roles autorises. */
    public static void require(String role, String... allowed) {
        if (Arrays.stream(allowed).noneMatch(a -> a.equalsIgnoreCase(role))) {
            throw new ForbiddenException("Operation reservee a : " + String.join(", ", allowed));
        }
    }

    /** 403 si un CLIENT consulte l'indemnisation d'un autre client. */
    public static void requireOwnerOrStaff(String ownerId, String requesterId, String role) {
        if (!isStaff(role) && !ownerId.equals(requesterId)) {
            throw new ForbiddenException("Acces refuse : indemnisation d'un autre client");
        }
    }
}
