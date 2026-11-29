package tn.esprit.insursmart.compensationservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * S3 : compensation-service -> contract-service, par son nom Eureka (load balancing cote client).
 * <p>
 * Lit le contrat via l'endpoint existant GET /api/contracts/{id}, qui renvoie deja les garanties
 * (franchise et plafond) : aucune modification n'est demandee a contract-service.
 * L'identite technique (en-tetes X-User-*) est ajoutee par ContractClientConfig.
 */
@FeignClient(name = "contract-service", configuration = ContractClientConfig.class)
public interface ContractClient {

    @GetMapping("/api/contracts/{id}")
    ContractView getContract(@PathVariable("id") Long id);
}
