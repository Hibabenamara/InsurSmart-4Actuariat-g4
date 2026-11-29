package tn.esprit.insursmart.compensationservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import tn.esprit.insursmart.compensationservice.config.Roles;
import tn.esprit.insursmart.compensationservice.dto.CalculationResponse;
import tn.esprit.insursmart.compensationservice.dto.CompensationResponse;
import tn.esprit.insursmart.compensationservice.dto.StatusUpdateRequest;
import tn.esprit.insursmart.compensationservice.entity.CompensationStatus;
import tn.esprit.insursmart.compensationservice.service.CompensationService;

import java.util.List;

/**
 * API des indemnisations. Il n'y a pas de POST de creation : une indemnisation nait uniquement
 * de l'evenement claim.approved (voir ClaimApprovedListener).
 * <p>
 * Identite (temporaire, jusqu'a Keycloak) : en-tetes X-User-Id et X-User-Role (CLIENT, AGENT, ADMIN).
 */
@RestController
@RequestMapping("/api/compensations")
@RequiredArgsConstructor
@Tag(name = "Indemnisations", description = "Calcul automatique, historique des calculs et paiement simule")
public class CompensationController {

    private final CompensationService compensationService;

    @Value("${server.port:8084}")
    private String port;

    @GetMapping("/hello")
    @Operation(summary = "Verifie que le service repond")
    public String hello() {
        return "Hello I'm Compensation Service on port " + port;
    }

    @GetMapping("/claim/{claimId}")
    @Operation(summary = "Indemnisation d'un sinistre", description = "Proprietaire du sinistre, AGENT ou ADMIN.")
    @ApiResponse(responseCode = "200", description = "Indemnisation trouvee")
    @ApiResponse(responseCode = "403", description = "Indemnisation d'un autre client",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Aucune indemnisation pour ce sinistre",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CompensationResponse getByClaim(
            @Parameter(description = "Id du sinistre", example = "501") @PathVariable Long claimId,
            @RequestHeader(Roles.USER_ID_HEADER) String userId,
            @RequestHeader(value = Roles.USER_ROLE_HEADER, defaultValue = Roles.CLIENT) String role) {
        return compensationService.getByClaimId(claimId, userId, role);
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Indemnisations d'un client", description = "Le client lui-meme, AGENT ou ADMIN.")
    @ApiResponse(responseCode = "200", description = "Indemnisations du client, les plus recentes d'abord")
    @ApiResponse(responseCode = "403", description = "Indemnisations d'un autre client",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public List<CompensationResponse> getByUser(
            @Parameter(description = "sub Keycloak du client", example = "abc-123") @PathVariable String userId,
            @RequestHeader(Roles.USER_ID_HEADER) String requesterId,
            @RequestHeader(value = Roles.USER_ROLE_HEADER, defaultValue = Roles.CLIENT) String role) {
        return compensationService.listForUser(userId, requesterId, role);
    }

    @GetMapping
    @Operation(summary = "Liste filtree par statut", description = "AGENT ou ADMIN. Sans filtre : toutes les indemnisations.")
    @ApiResponse(responseCode = "200", description = "Indemnisations, les plus recentes d'abord")
    @ApiResponse(responseCode = "403", description = "Role insuffisant",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public List<CompensationResponse> list(
            @Parameter(description = "CALCULATED, APPROVED, PAID ou CANCELLED") @RequestParam(required = false) CompensationStatus status,
            @RequestHeader(value = Roles.USER_ROLE_HEADER, defaultValue = Roles.CLIENT) String role) {
        return compensationService.list(status, role);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detail d'une indemnisation", description = "Proprietaire, AGENT ou ADMIN.")
    @ApiResponse(responseCode = "200", description = "Indemnisation trouvee")
    @ApiResponse(responseCode = "403", description = "Indemnisation d'un autre client",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Indemnisation introuvable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CompensationResponse getById(
            @Parameter(description = "Id de l'indemnisation", example = "77") @PathVariable Long id,
            @RequestHeader(Roles.USER_ID_HEADER) String userId,
            @RequestHeader(value = Roles.USER_ROLE_HEADER, defaultValue = Roles.CLIENT) String role) {
        return compensationService.getById(id, userId, role);
    }

    @PostMapping("/{id}/recalculate")
    @Operation(summary = "Relancer le calcul (S3)",
            description = "AGENT. Relit franchise et plafond chez contract-service ; possible seulement au statut CALCULATED.")
    @ApiResponse(responseCode = "200", description = "Indemnisation recalculee, nouveau calcul ajoute a l'historique")
    @ApiResponse(responseCode = "403", description = "Role insuffisant",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Indemnisation ou contrat introuvable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Indemnisation deja validee, payee ou annulee",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "contract-service indisponible",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CompensationResponse recalculate(
            @Parameter(description = "Id de l'indemnisation", example = "77") @PathVariable Long id,
            @RequestHeader(value = Roles.USER_ROLE_HEADER, defaultValue = Roles.CLIENT) String role) {
        return compensationService.recalculate(id, role);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Valider, payer (simule) ou annuler",
            description = "AGENT. CALCULATED -> APPROVED -> PAID ; CANCELLED (motif obligatoire) depuis CALCULATED ou APPROVED. "
                    + "Le passage a PAID publie compensation.paid.")
    @ApiResponse(responseCode = "200", description = "Statut modifie")
    @ApiResponse(responseCode = "400", description = "Statut inconnu ou motif manquant",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Role insuffisant",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Indemnisation introuvable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Transition interdite",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CompensationResponse updateStatus(
            @Parameter(description = "Id de l'indemnisation", example = "77") @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request,
            @RequestHeader(value = Roles.USER_ROLE_HEADER, defaultValue = Roles.CLIENT) String role) {
        return compensationService.updateStatus(id, request, role);
    }

    @GetMapping("/{id}/calculations")
    @Operation(summary = "Historique des calculs (audit)", description = "AGENT ou ADMIN, du plus ancien au plus recent.")
    @ApiResponse(responseCode = "200", description = "Calculs de l'indemnisation")
    @ApiResponse(responseCode = "403", description = "Role insuffisant",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Indemnisation introuvable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public List<CalculationResponse> calculations(
            @Parameter(description = "Id de l'indemnisation", example = "77") @PathVariable Long id,
            @RequestHeader(value = Roles.USER_ROLE_HEADER, defaultValue = Roles.CLIENT) String role) {
        return compensationService.calculations(id, role);
    }
}
