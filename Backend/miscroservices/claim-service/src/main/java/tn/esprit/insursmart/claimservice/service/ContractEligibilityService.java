package tn.esprit.insursmart.claimservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.insursmart.claimservice.client.ContractServiceClient;
import tn.esprit.insursmart.claimservice.client.EligibilityResponse;
import tn.esprit.insursmart.claimservice.exception.BadRequestException;
import tn.esprit.insursmart.claimservice.exception.ResourceNotFoundException;
import tn.esprit.insursmart.claimservice.exception.ServiceUnavailableException;

import java.time.LocalDate;

/**
 * S2 : verification synchrone de l'eligibilite du contrat via OpenFeign + Eureka,
 * protegee par un circuit breaker Resilience4j (fallback = 503).
 */
@Slf4j
@Service
public class ContractEligibilityService {

    private final ContractServiceClient contractServiceClient;
    private final CircuitBreakerFactory<?, ?> cbFactory;

    public ContractEligibilityService(ContractServiceClient contractServiceClient,
                                      CircuitBreakerFactory<?, ?> cbFactory) {
        this.contractServiceClient = contractServiceClient;
        this.cbFactory = cbFactory;
    }

    public void assertEligible(Long contractId, String userId, LocalDate incidentDate) {
        EligibilityResponse result = cbFactory.create("contractService").run(
                () -> {
                    try {
                        return contractServiceClient.checkEligibility(contractId, userId, incidentDate);
                    } catch (ResourceNotFoundException e) {
                        // 404 metier : ne doit pas ouvrir le circuit breaker
                        return new EligibilityResponse(contractId, false, "Contrat introuvable");
                    }
                },
                ex -> {
                    log.warn("S2 OpenFeign contract-service en echec ({}) -> fallback 503", ex.toString());
                    throw new ServiceUnavailableException(
                            "Service contrat indisponible, reessayez plus tard (fallback)");
                });

        if (result == null || !result.eligible()) {
            throw new BadRequestException(result == null ? "Contrat non eligible" : result.reason());
        }
    }
}
