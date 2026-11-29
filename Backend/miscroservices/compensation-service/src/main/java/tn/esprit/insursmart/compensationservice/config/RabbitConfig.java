package tn.esprit.insursmart.compensationservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static tn.esprit.insursmart.compensationservice.messaging.MessagingNames.*;

/**
 * Topologie RabbitMQ de compensation-service (declaree automatiquement au demarrage) :
 * <pre>
 * insursmart.events (topic) --claim.approved--> compensation.claim-approved --(echec temporaire)--> .retry
 *                                                     ^                                            |
 *                                                     +------------ TTL expire (2 s, 4 s) ---------+
 * echec definitif, 3e echec ou erreur imprevue -----------------> compensation.claim-approved.dlq
 * </pre>
 * Les files sont durables et chaque consommateur a la sienne (dossier, section 06).
 */
@Configuration
public class RabbitConfig {

    /** Exchange commun a toute l'equipe : meme declaration (topic, durable) chez chaque service. */
    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /** File principale. Un message rejete sans requeue (erreur imprevue) part en DLQ. */
    @Bean
    Queue claimApprovedQueue() {
        return QueueBuilder.durable(CLAIM_APPROVED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(CLAIM_APPROVED_DLQ)
                .build();
    }

    /** File d'attente des nouveaux essais : a l'expiration du TTL du message, retour dans la file principale. */
    @Bean
    Queue claimApprovedRetryQueue() {
        return QueueBuilder.durable(CLAIM_APPROVED_RETRY_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(CLAIM_APPROVED_QUEUE)
                .build();
    }

    @Bean
    Queue claimApprovedDeadLetterQueue() {
        return QueueBuilder.durable(CLAIM_APPROVED_DLQ).build();
    }

    @Bean
    Binding claimApprovedBinding(Queue claimApprovedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(claimApprovedQueue).to(eventsExchange).with(CLAIM_APPROVED);
    }
}
