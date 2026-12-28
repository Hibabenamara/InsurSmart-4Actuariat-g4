package tn.esprit.insursmart.claimservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Commentaire optionnel lors de la prise en charge (PENDING → UNDER_REVIEW)")
public record ReviewRequest(
        @Schema(description = "Commentaire de l'agent", example = "Dossier pris en charge pour vérification")
        @Size(max = 1000) String comment) {}
