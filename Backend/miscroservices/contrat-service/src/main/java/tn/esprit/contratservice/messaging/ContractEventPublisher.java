package tn.esprit.contratservice.messaging;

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
 * Producer RabbitMQ : publie sur insursmart.events APRES le commit MySQL.
 * Un echec d'envoi est journalise, il n'annule pas la souscription (cours : atomicite).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContractEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(OutboundEvent event) {
        EventEnvelope<ContractEventPayload> envelope = EventEnvelope.of(event.routingKey(), event.payload());
        try {
            Message message = MessageBuilder.withBody(jsonMapper.writeValueAsBytes(envelope))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding("UTF-8")
                    .setMessageId(envelope.eventId())
                    .setType(envelope.eventType())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)   // message persistant
                    .build();
            rabbitTemplate.send(MessagingNames.EXCHANGE, event.routingKey(), message);
            log.info("Evenement {} publie sur RabbitMQ (eventId={}, payload={})",
                    envelope.eventType(), envelope.eventId(), event.payload());
        } catch (RuntimeException e) {
            log.error("Publication de {} impossible : {}", event.routingKey(), e.getMessage());
        }
    }
}