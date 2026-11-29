package tn.esprit.insursmart.compensationservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.insursmart.compensationservice.client.ContractClient;
import tn.esprit.insursmart.compensationservice.client.ContractView;
import tn.esprit.insursmart.compensationservice.exception.ResourceNotFoundException;
import tn.esprit.insursmart.compensationservice.exception.ServiceUnavailableException;

/**
 * Appel S3 protege par le circuit breaker "contractService" (timeout, ouverture apres echecs, fallback).
 * On ne suppose jamais une franchise ou un plafond : si contract-service ne repond pas, on echoue
 * proprement (503 en synchrone, calcul reporte pour un evenement).
 */
@Slf4j
@Service
public class ContractGateway {

    public static final String CIRCUIT_BREAKER = "contractService";

    private final ContractClient contractClient;
    private final CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    public ContractGateway(ContractClient contractClient, CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this.contractClient = contractClient;
        this.circuitBreakerFactory = circuitBreakerFactory;
    }

    public ContractView getContract(Long contractId) {
        return circuitBreakerFactory.create(CIRCUIT_BREAKER).run(
                () -> contractClient.getContract(contractId),
                failure -> {
                    ResourceNotFoundException notFound = findNotFound(failure);
                    if (notFound != null) {
                        throw notFound;
                    }
                    log.warn("S3 en echec pour le contrat {} ({}) -> fallback 503", contractId, failure.toString());
                    throw new ServiceUnavailableException(
                            "contract-service indisponible : franchise et plafond inaccessibles, calcul reporte");
                });
    }

    private static ResourceNotFoundException findNotFound(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof ResourceNotFoundException nf) {
                return nf;
            }
        }
        return null;
    }
}
