package tn.esprit.insursmart.compensationservice.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Format commun d'un evenement InsurSmart (dossier, section 06) :
 * <pre>{ "eventId": "...", "eventType": "claim.created", "occurredAt": "...", "producer": "...", "payload": {...} }</pre>
 * L'eventId rend les consommateurs idempotents.
 */
public record EventEnvelope<T>(String eventId, String eventType, Instant occurredAt, String producer, T payload) {

    public static <T> EventEnvelope<T> of(String eventType, T payload) {
        return new EventEnvelope<>(UUID.randomUUID().toString(), eventType, Instant.now(),
                MessagingNames.PRODUCER, payload);
    }
}
