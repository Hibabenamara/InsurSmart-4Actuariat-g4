package tn.esprit.contratservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.contratservice.client.ClientServiceClient;
import tn.esprit.contratservice.exception.ResourceNotFoundException;
import tn.esprit.contratservice.exception.ServiceUnavailableException;

/**
 * S1 : avant une souscription, verifier que le client existe et est ACTIVE dans client-service.
 * Appel synchrone par OpenFeign, protege par un circuit breaker Resilience4j (fallback = 503).
 */
@Slf4j
@Service
public class ClientVerificationService {

    private final ClientServiceClient clientServiceClient;
    private final CircuitBreakerFactory<?, ?> cbFactory;
    private final boolean enabled;

    public ClientVerificationService(ClientServiceClient clientServiceClient,
                                     CircuitBreakerFactory<?, ?> cbFactory,
                                     @Value("${contract.client-check.enabled:true}") boolean enabled) {
        this.clientServiceClient = clientServiceClient;
        this.cbFactory = cbFactory;
        this.enabled = enabled;
    }

    public void assertClientExists(String userId) {
        if (!enabled) {
            log.warn("Verification S1 desactivee pour userId={}", userId);
            return;
        }
        Boolean active = cbFactory.create("clientService").run(
                () -> clientServiceClient.isActive(userId),
                ex -> {
                    if (ex instanceof ResourceNotFoundException) {
                        return false;                       // 404 : client inconnu
                    }
                    log.warn("S1 en echec ({}) -> fallback 503", ex.toString());
                    throw new ServiceUnavailableException(
                            "Service client indisponible, souscription refusee. Reessayez plus tard (fallback)");
                });
        if (!Boolean.TRUE.equals(active)) {
            throw new ResourceNotFoundException("Client " + userId + " introuvable ou inactif");
        }
    }
}