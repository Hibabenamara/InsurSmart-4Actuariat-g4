package tn.esprit.insursmart.compensationservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.insursmart.compensationservice.entity.CompensationStatus;

@Schema(description = "Changement de statut : CALCULATED -> APPROVED -> PAID, ou CANCELLED depuis CALCULATED / APPROVED")
public record StatusUpdateRequest(
        @Schema(description = "Nouveau statut", example = "APPROVED")
        @NotNull(message = "status est obligatoire")
        CompensationStatus status,

        @Schema(description = "Motif (obligatoire pour CANCELLED)", example = "Dossier valide", nullable = true)
        @Size(max = 1000, message = "reason ne doit pas depasser 1000 caracteres")
        String reason
) {
}
