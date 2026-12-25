package tn.esprit.contratservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import tn.esprit.contratservice.dto.ContractResponse;
import tn.esprit.contratservice.dto.EligibilityResponse;
import tn.esprit.contratservice.service.CoverageService;

import java.time.LocalDate;

/**
 * Endpoints internes, appeles de service a service via Eureka (pas via la Gateway).
 * Sans jeton : autorises par SecurityConfig (/internal/**).
 */
@Tag(name = "internal", description = "Appels inter-microservices (S2, S3)")
@RestController
@RequestMapping("/internal/contracts")
@RequiredArgsConstructor
public class InternalContractController {

    private final CoverageService coverageService;

    @Operation(summary = "S2 - eligibilite d'un contrat (claim-service)")
    @GetMapping("/{id}/eligibility")
    public EligibilityResponse eligibility(@PathVariable Long id,
                                           @RequestParam(required = false) String userId,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate incidentDate) {
        return coverageService.eligibility(id, userId, incidentDate);
    }

    @Operation(summary = "S3 - contrat et garanties (compensation-service)")
    @GetMapping("/{id}/guarantees")
    public ContractResponse guarantees(@PathVariable Long id) {
        return coverageService.coverage(id);
    }
}