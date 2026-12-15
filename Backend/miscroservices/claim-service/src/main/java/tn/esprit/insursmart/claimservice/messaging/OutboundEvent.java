package tn.esprit.insursmart.claimservice.messaging;

/** Evenement publie seulement apres le commit de la transaction locale. */
public record OutboundEvent(String routingKey, ClaimEventPayload payload) {
}
