package tn.esprit.insursmart.compensationservice.messaging;

/**
 * Evenement interne a l'application : demande de publication RabbitMQ.
 * Il est emis dans la transaction metier et n'est envoye qu'apres son commit
 * (voir CompensationEventPublisher), pour ne jamais annoncer un fait annule par un rollback.
 */
public record OutboundEvent(String routingKey, CompensationEventPayload payload) {
}
