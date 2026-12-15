package tn.esprit.insursmart.claimservice.messaging;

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

/** Publie sur insursmart.events apres le commit. Un echec d'envoi est journalise, pas propage. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(OutboundEvent event) {
        EventEnvelope<ClaimEventPayload> envelope = EventEnvelope.of(event.routingKey(), event.payload());
        try {
            Message message = MessageBuilder.withBody(jsonMapper.writeValueAsBytes(envelope))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding("UTF-8")
                    .setMessageId(envelope.eventId())
                    .setType(envelope.eventType())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .build();
            rabbitTemplate.send(MessagingNames.EXCHANGE, event.routingKey(), message);
            log.info("{} publie (eventId={}, claimId={})", envelope.eventType(), envelope.eventId(),
                    event.payload().claimId());
        } catch (RuntimeException e) {
            log.error("Publication de {} impossible pour le sinistre {} : {}", event.routingKey(),
                    event.payload().claimId(), e.getMessage());
        }
    }
}
