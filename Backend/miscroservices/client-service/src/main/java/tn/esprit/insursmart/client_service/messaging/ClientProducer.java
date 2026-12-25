package tn.esprit.insursmart.client_service.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import static tn.esprit.insursmart.client_service.messaging.MessagingNames.*;

@Service
public class ClientProducer {

    private final RabbitTemplate rabbitTemplate;

    public ClientProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        rabbitTemplate.convertAndSend(EXCHANGE, CLIENT_CREATED, message);
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}