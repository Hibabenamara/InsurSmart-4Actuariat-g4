package tn.esprit.insursmart.compensationservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** Garantie d'un contrat telle que renvoyee par contract-service (GuaranteeResponse). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GuaranteeView(Long id, String name, BigDecimal coverageLimit, BigDecimal deductible) {
}
