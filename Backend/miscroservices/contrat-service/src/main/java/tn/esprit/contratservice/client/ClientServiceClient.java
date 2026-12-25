package tn.esprit.contratservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * S1 : contract-service -> client-service, par son nom Eureka (aucune URL en dur).
 * Spring Cloud LoadBalancer choisit l'instance a chaque appel.
 */
@FeignClient(name = "client-service", configuration = ClientServiceClientConfig.class)
public interface ClientServiceClient {

    /** true = client ACTIVE, false = INACTIVE ; 404 = client inconnu. */
    @GetMapping("/internal/clients/{keycloakUserId}/exists")
    Boolean isActive(@PathVariable("keycloakUserId") String keycloakUserId);
}