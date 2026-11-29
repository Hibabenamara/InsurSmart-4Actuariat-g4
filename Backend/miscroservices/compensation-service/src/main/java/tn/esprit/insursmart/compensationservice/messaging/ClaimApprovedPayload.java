package tn.esprit.insursmart.compensationservice.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** Payload de claim.approved (producteur : claim-service). Les champs supplementaires sont ignores. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClaimApprovedPayload(Long claimId, String userId, Long contractId, BigDecimal estimatedDamage) {

    /** Message inexploitable s'il manque une donnee indispensable au calcul. */
    public String missingField() {
        if (claimId == null) return "claimId";
        if (userId == null || userId.isBlank()) return "userId";
        if (contractId == null) return "contractId";
        if (estimatedDamage == null) return "estimatedDamage";
        return null;
    }
}
