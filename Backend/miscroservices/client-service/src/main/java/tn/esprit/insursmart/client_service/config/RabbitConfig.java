package tn.esprit.insursmart.client_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static tn.esprit.insursmart.client_service.messaging.MessagingNames.*;

@Configuration
public class RabbitConfig {

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue clientCreatedQueue() {
        return QueueBuilder.durable(CLIENT_CREATED_QUEUE).build();
    }

    @Bean
    Binding clientCreatedBinding(Queue clientCreatedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(clientCreatedQueue).to(eventsExchange).with(CLIENT_CREATED);
    }
}