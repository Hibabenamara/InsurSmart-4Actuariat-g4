package tn.esprit.insursmart.claimservice.exception;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Format d'erreur JSON retourné par claim-service")
public record ApiError(
        @Schema(description = "Horodatage de l'erreur") LocalDateTime timestamp,
        @Schema(description = "Code HTTP", example = "400") int status,
        @Schema(description = "Libellé HTTP", example = "Bad Request") String error,
        @Schema(description = "Détail fonctionnel ou technique", example = "Contrat non eligible") String message) {
    public static ApiError of(int status, String error, String message) {
        return new ApiError(LocalDateTime.now(), status, error, message);
    }
}
