package tn.esprit.insursmart.claimservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.insursmart.claimservice.entity.ClaimStatus;

/** decision : APPROVED ou REJECTED. reason obligatoire en cas de rejet. */
@Schema(description = "Décision de l'agent sur un sinistre UNDER_REVIEW")
public record DecisionRequest(
        @Schema(description = "Décision finale : APPROVED ou REJECTED", example = "APPROVED")
        @NotNull(message = "decision est obligatoire") ClaimStatus decision,
        @Schema(description = "Motif de la décision (obligatoire si REJECTED)", example = "Sinistre couvert par la garantie")
        @Size(max = 1000) String reason
) {}
