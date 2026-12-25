package tn.esprit.contratservice.messaging;

import java.time.Instant;
import java.util.UUID;

/** Format commun d'un evenement InsurSmart (README) ; eventId rend le consommateur idempotent. */
public record EventEnvelope<T>(String eventId, String eventType, Instant occurredAt, String producer, T payload) {

    public static <T> EventEnvelope<T> of(String eventType, T payload) {
        return new EventEnvelope<>(UUID.randomUUID().toString(), eventType, Instant.now(),
                MessagingNames.PRODUCER, payload);
    }
}