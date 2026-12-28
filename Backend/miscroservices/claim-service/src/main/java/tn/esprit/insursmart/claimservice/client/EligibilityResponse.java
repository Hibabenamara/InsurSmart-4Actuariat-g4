package tn.esprit.insursmart.claimservice.client;

public record EligibilityResponse(Long contractId, boolean eligible, String reason) {
}
