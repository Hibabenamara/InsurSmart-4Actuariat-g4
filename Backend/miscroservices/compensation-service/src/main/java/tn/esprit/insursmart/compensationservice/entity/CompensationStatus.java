package tn.esprit.insursmart.compensationservice.entity;

import java.util.Map;
import java.util.Set;

/**
 * Cycle de vie d'une indemnisation.
 * <pre>
 * CALCULATED --(agent valide)--> APPROVED --(paiement simule)--> PAID
 *      \                             \
 *       +-------> CANCELLED <---------+
 * </pre>
 * Toute autre transition est refusee (409).
 */
public enum CompensationStatus {
    CALCULATED, APPROVED, PAID, CANCELLED;

    private static final Map<CompensationStatus, Set<CompensationStatus>> TRANSITIONS = Map.of(
            CALCULATED, Set.of(APPROVED, CANCELLED),
            APPROVED, Set.of(PAID, CANCELLED),
            PAID, Set.of(),
            CANCELLED, Set.of());

    public boolean canMoveTo(CompensationStatus target) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }
}
