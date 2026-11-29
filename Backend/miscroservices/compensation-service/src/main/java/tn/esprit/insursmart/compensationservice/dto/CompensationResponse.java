package tn.esprit.insursmart.compensationservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.insursmart.compensationservice.entity.CompensationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Indemnisation d'un sinistre")
public record CompensationResponse(
        @Schema(example = "77") Long id,
        @Schema(example = "501") Long claimId,
        @Schema(example = "abc-123") String userId,
        @Schema(example = "102") Long contractId,
        @Schema(example = "1800.00") BigDecimal claimedAmount,
        @Schema(example = "200.00") BigDecimal deductible,
        @Schema(example = "5000.00") BigDecimal coverageLimit,
        @Schema(example = "1600.00") BigDecimal approvedAmount,
        @Schema(example = "CALCULATED") CompensationStatus status,
        @Schema(nullable = true) String statusReason,
        LocalDateTime calculatedAt,
        @Schema(nullable = true) LocalDateTime paidAt
) {
}
