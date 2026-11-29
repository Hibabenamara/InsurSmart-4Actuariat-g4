package tn.esprit.insursmart.compensationservice.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publie compensation.created / compensation.paid sur insursmart.events,
 * UNIQUEMENT apres le commit de la transaction locale (dossier : "publication apres la validation
 * de la transaction locale"). Messages JSON persistants ; messageId = eventId.
 * La reponse HTTP ne depend jamais des consommateurs : une erreur d'envoi est journalisee, pas propagee.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompensationEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(OutboundEvent event) {
        EventEnvelope<CompensationEventPayload> envelope = EventEnvelope.of(event.routingKey(), event.payload());
        try {
            Message message = MessageBuilder.withBody(jsonMapper.writeValueAsBytes(envelope))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding("UTF-8")
                    .setMessageId(envelope.eventId())
                    .setType(envelope.eventType())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .build();
            rabbitTemplate.send(MessagingNames.EXCHANGE, event.routingKey(), message);
            log.info("{} publie (eventId={}, compensationId={})", envelope.eventType(), envelope.eventId(),
                    event.payload().compensationId());
        } catch (RuntimeException e) {
            log.error("Publication de {} impossible pour l'indemnisation {} : {}", event.routingKey(),
                    event.payload().compensationId(), e.getMessage());
        }
    }
}
