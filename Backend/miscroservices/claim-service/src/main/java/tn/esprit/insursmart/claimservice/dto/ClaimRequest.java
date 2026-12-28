package tn.esprit.insursmart.claimservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Requête de création ou de modification d'un sinistre")
public record ClaimRequest(
        @Schema(description = "ID du contrat d'assurance (vérifié via contract-service)", example = "1")
        @NotNull(message = "contractId est obligatoire") Long contractId,
        @Schema(description = "Date du sinistre (passée ou présente)", example = "2026-12-20")
        @NotNull(message = "incidentDate est obligatoire")
        @PastOrPresent(message = "incidentDate ne peut pas etre dans le futur") LocalDate incidentDate,
        @Schema(description = "Description détaillée de l'incident", example = "Collision à faible vitesse, pare-choc avant")
        @NotBlank(message = "description est obligatoire")
        @Size(max = 2000) String description,
        @Schema(description = "Lieu de l'incident", example = "Tunis")
        @Size(max = 255) String incidentLocation,
        @Schema(description = "Montant estimé des dommages (DT)", example = "1800.00")
        @NotNull(message = "estimatedDamage est obligatoire")
        @Positive(message = "estimatedDamage doit etre > 0")
        @Digits(integer = 10, fraction = 2) BigDecimal estimatedDamage
) {}
