package tn.esprit.insursmart.claimservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static tn.esprit.insursmart.claimservice.messaging.MessagingNames.*;

@Configuration
public class RabbitConfig {

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue compensationPaidQueue() {
        return QueueBuilder.durable(COMPENSATION_PAID_QUEUE).build();
    }

    @Bean
    Binding compensationPaidBinding(Queue compensationPaidQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(compensationPaidQueue).to(eventsExchange).with(COMPENSATION_PAID);
    }
}
