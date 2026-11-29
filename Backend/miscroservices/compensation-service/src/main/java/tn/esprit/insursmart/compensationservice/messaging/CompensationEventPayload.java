package tn.esprit.insursmart.compensationservice.messaging;

import tn.esprit.insursmart.compensationservice.entity.Compensation;

import java.math.BigDecimal;

/**
 * Payload commun de compensation.created et compensation.paid.
 * <p>
 * Le dossier liste au minimum compensationId, claimId et approvedAmount (created) /
 * compensationId, claimId, userId (paid). userId, contractId et status sont ajoutes pour que
 * notification-service sache qui notifier sans appeler personne : c'est un sur-ensemble,
 * donc aucun consommateur prevu par le dossier n'est casse.
 */
public record CompensationEventPayload(Long compensationId, Long claimId, String userId, Long contractId,
                                       BigDecimal approvedAmount, String status) {

    public static CompensationEventPayload from(Compensation c) {
        return new CompensationEventPayload(c.getId(), c.getClaimId(), c.getUserId(), c.getContractId(),
                c.getApprovedAmount(), c.getStatus().name());
    }
}
