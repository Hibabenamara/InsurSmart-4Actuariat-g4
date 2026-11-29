package tn.esprit.insursmart.compensationservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Trace d'un calcul d'indemnisation (audit)")
public record CalculationResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Meilleure garantie : 'Dommages collision' ; min(max(0, 1800.00 - 200.00), 5000.00) = 1600.00")
        String rule,
        @Schema(example = "1600.00") BigDecimal eligibleAmount,
        @Schema(example = "200.00") BigDecimal deductibleApplied,
        @Schema(example = "5000.00") BigDecimal ceilingApplied,
        @Schema(example = "1600.00") BigDecimal result,
        LocalDateTime computedAt
) {
}
