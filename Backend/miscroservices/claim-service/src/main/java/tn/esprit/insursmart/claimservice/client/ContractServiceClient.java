package tn.esprit.insursmart.claimservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

/**
 * S2 : claim-service -> contract-service via Eureka (aucune URL en dur).
 */
@FeignClient(name = "contract-service", configuration = ContractServiceClientConfig.class)
public interface ContractServiceClient {

    @GetMapping("/internal/contracts/{id}/eligibility")
    EligibilityResponse checkEligibility(
            @PathVariable("id") Long contractId,
            @RequestParam("userId") String userId,
            @RequestParam("incidentDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate incidentDate);
}
