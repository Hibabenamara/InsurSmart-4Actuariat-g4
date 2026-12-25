package tn.esprit.contratservice.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static tn.esprit.contratservice.messaging.MessagingNames.*;

/**
 * Exchange topic commun + file de notification-service.
 * Declarer une queue est idempotent (cours) : on la declare ici pour qu'aucun message ne soit perdu
 * tant que notification-service n'est pas encore branche sur RabbitMQ.
 */
@Configuration
public class RabbitConfig {

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);   // durable
    }

    @Bean
    Queue notificationContractQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE).build();
    }

    @Bean
    Binding subscriptionBinding(Queue notificationContractQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(notificationContractQueue).to(eventsExchange).with("subscription.*");
    }

    @Bean
    Binding contractBinding(Queue notificationContractQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(notificationContractQueue).to(eventsExchange).with("contract.*");
    }
}