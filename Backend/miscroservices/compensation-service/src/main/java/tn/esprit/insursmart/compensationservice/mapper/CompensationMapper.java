package tn.esprit.insursmart.compensationservice.mapper;

import tn.esprit.insursmart.compensationservice.dto.CalculationResponse;
import tn.esprit.insursmart.compensationservice.dto.CompensationResponse;
import tn.esprit.insursmart.compensationservice.entity.Compensation;
import tn.esprit.insursmart.compensationservice.entity.CompensationCalculation;

/** Conversion entite -> DTO : les entites ne sont jamais exposees par l'API. */
public final class CompensationMapper {

    private CompensationMapper() {
    }

    public static CompensationResponse toResponse(Compensation c) {
        return new CompensationResponse(c.getId(), c.getClaimId(), c.getUserId(), c.getContractId(),
                c.getClaimedAmount(), c.getDeductible(), c.getCoverageLimit(), c.getApprovedAmount(),
                c.getStatus(), c.getStatusReason(), c.getCalculatedAt(), c.getPaidAt());
    }

    public static CalculationResponse toResponse(CompensationCalculation calc) {
        return new CalculationResponse(calc.getId(), calc.getRule(), calc.getEligibleAmount(),
                calc.getDeductibleApplied(), calc.getCeilingApplied(), calc.getResult(), calc.getComputedAt());
    }
}
