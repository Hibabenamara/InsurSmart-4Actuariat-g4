package tn.esprit.contratservice.messaging;

/** Payload commun de subscription.requested et contract.activated (petit : des identifiants). */
public record ContractEventPayload(Long subscriptionId, Long contractId, String userId,
                                   String insuranceType, String policyNumber, String status) {
}