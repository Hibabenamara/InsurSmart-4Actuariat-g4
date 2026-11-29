package tn.esprit.insursmart.compensationservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * compensation-service (MS4) : calcule automatiquement l'indemnisation d'un sinistre accepte.
 * <p>
 * Une indemnisation nait uniquement de l'evenement RabbitMQ claim.approved (une seule par sinistre),
 * la franchise et le plafond sont lus aupres de contract-service (S3, OpenFeign),
 * puis compensation.created / compensation.paid sont publies sur l'exchange insursmart.events.
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class CompensationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CompensationServiceApplication.class, args);
    }
}
