package tn.esprit.contratservice.dto;

/** S2 : reponse d'eligibilite d'un contrat pour un sinistre. */
public record EligibilityResponse(Long contractId, boolean eligible, String reason) {}