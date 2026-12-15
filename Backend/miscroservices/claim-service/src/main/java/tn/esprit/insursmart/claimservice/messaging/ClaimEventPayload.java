package tn.esprit.insursmart.claimservice.messaging;

import java.math.BigDecimal;

/**
 * Payload commun claim.created / claim.approved / claim.rejected.
 * {@code estimatedDamage} est requis par compensation-service sur claim.approved.
 */
public record ClaimEventPayload(Long claimId, String userId, Long contractId,
                                BigDecimal estimatedDamage, String status) {
}
