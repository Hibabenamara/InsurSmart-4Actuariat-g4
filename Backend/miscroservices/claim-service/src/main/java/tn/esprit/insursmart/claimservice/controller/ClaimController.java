package tn.esprit.insursmart.claimservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tn.esprit.insursmart.claimservice.config.ClaimSettings;
import tn.esprit.insursmart.claimservice.dto.ClaimRequest;
import tn.esprit.insursmart.claimservice.dto.ClaimResponse;
import tn.esprit.insursmart.claimservice.dto.DecisionRequest;
import tn.esprit.insursmart.claimservice.dto.DocumentResponse;
import tn.esprit.insursmart.claimservice.dto.HistoryResponse;
import tn.esprit.insursmart.claimservice.dto.ReviewRequest;
import tn.esprit.insursmart.claimservice.exception.ApiError;
import tn.esprit.insursmart.claimservice.security.CurrentUser;
import tn.esprit.insursmart.claimservice.service.ClaimService;

import java.net.URI;
import java.util.List;

/**
 * L'identite et le role viennent du JWT Keycloak (sub + roles de realm).
 * La Gateway doit transmettre l'en-tete Authorization.
 */
@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
@Tag(name = "Sinistres", description = "CRUD complet, pièces jointes, examen/décision agent et historique")
@SecurityRequirement(name = "bearerAuth")
public class ClaimController {

    private final ClaimService claimService;
    private final CurrentUser currentUser;
    private final ClaimSettings settings;

    @Value("${server.port}")
    private String port;

    @Operation(summary = "Endpoint de test public",
            description = "Retourne le message de bienvenue (Config Server, rafraîchi via POST /actuator/refresh) et le port de l'instance.")
    @ApiResponse(responseCode = "200", description = "Service disponible")
    @SecurityRequirements
    @GetMapping("/hello")
    public String hello() {
        return settings.welcomeMessage() + " on port " + port;
    }

    @Operation(summary = "Déclarer un sinistre",
            description = "Vérifie l'éligibilité du contrat auprès de contract-service (OpenFeign S2 + Resilience4j), crée le sinistre en statut PENDING et publie claim.created sur RabbitMQ.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Sinistre créé (PENDING)"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou contrat non éligible / introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Sinistre identique déjà en cours (PENDING / UNDER_REVIEW)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "contract-service indisponible (circuit breaker / fallback)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public ResponseEntity<ClaimResponse> create(@Valid @RequestBody ClaimRequest request) {
        ClaimResponse created = claimService.create(request, currentUser.id());
        return ResponseEntity.created(URI.create("/api/claims/" + created.id())).body(created);
    }

    @Operation(summary = "Lister les sinistres",
            description = "Un CLIENT ne voit que ses propres sinistres ; un AGENT ou ADMIN voit tous les sinistres.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste retournée"),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public List<ClaimResponse> list() {
        return claimService.list(currentUser.id(), currentUser.role());
    }

    @Operation(summary = "Consulter un sinistre par son identifiant",
            description = "Accessible au propriétaire du dossier, à un AGENT ou à un ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sinistre trouvé"),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Ce sinistre appartient à un autre client",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Sinistre introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public ClaimResponse get(@Parameter(description = "ID du sinistre") @PathVariable Long id) {
        return claimService.get(id, currentUser.id(), currentUser.role());
    }

    @Operation(summary = "Modifier un sinistre (statut PENDING uniquement)",
            description = "Permet au propriétaire ou au staff de corriger un sinistre tant qu'il n'est pas encore pris en charge. Si le contrat ou la date change, l'éligibilité est revérifiée via OpenFeign (S2).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sinistre mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou contrat non éligible",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Accès refusé (autre client)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Sinistre introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Statut non modifiable (différent de PENDING) ou doublon",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "contract-service indisponible (fallback)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public ClaimResponse update(
            @Parameter(description = "ID du sinistre") @PathVariable Long id,
            @Valid @RequestBody ClaimRequest request) {
        return claimService.update(id, request, currentUser.id(), currentUser.role());
    }

    @Operation(summary = "Supprimer / annuler un sinistre (statut PENDING uniquement)",
            description = "Accessible au propriétaire ou au staff tant que le sinistre est en statut PENDING.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Sinistre supprimé"),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Accès refusé (autre client)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Sinistre introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Statut non supprimable (différent de PENDING)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public void delete(@Parameter(description = "ID du sinistre") @PathVariable Long id) {
        claimService.delete(id, currentUser.id(), currentUser.role());
    }

    @Operation(summary = "Ajouter une pièce jointe au sinistre",
            description = "Upload multipart (max 5 MB). Interdit sur un sinistre REJECTED ou PAID.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pièce jointe enregistrée"),
            @ApiResponse(responseCode = "400", description = "Fichier vide ou nom invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Accès refusé (autre client)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Sinistre introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Ajout interdit sur un sinistre REJECTED ou PAID",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "413", description = "Fichier trop volumineux (> 5 MB)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public DocumentResponse upload(
            @Parameter(description = "ID du sinistre") @PathVariable Long id,
            @RequestPart("file") MultipartFile file) {
        return claimService.addDocument(id, file, currentUser.id(), currentUser.role());
    }

    @Operation(summary = "Prendre en charge un sinistre (AGENT / ADMIN)",
            description = "Fait passer le sinistre de PENDING à UNDER_REVIEW.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sinistre passé en UNDER_REVIEW"),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant (réservé AGENT / ADMIN)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Sinistre introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Transition invalide (statut actuel ≠ PENDING)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public ClaimResponse review(
            @Parameter(description = "ID du sinistre") @PathVariable Long id,
            @Valid @RequestBody(required = false) ReviewRequest request) {
        return claimService.review(id, request == null ? null : request.comment(), currentUser.id(), currentUser.role());
    }

    @Operation(summary = "Rendre une décision sur un sinistre (AGENT / ADMIN)",
            description = "Fait passer le sinistre de UNDER_REVIEW à APPROVED ou REJECTED (motif obligatoire si REJECTED) et publie claim.approved / claim.rejected sur RabbitMQ.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Décision enregistrée"),
            @ApiResponse(responseCode = "400", description = "Décision invalide ou motif manquant en cas de rejet",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant (réservé AGENT / ADMIN)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Sinistre introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Transition invalide (statut actuel ≠ UNDER_REVIEW)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping("/{id}/decision")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public ClaimResponse decision(
            @Parameter(description = "ID du sinistre") @PathVariable Long id,
            @Valid @RequestBody DecisionRequest request) {
        return claimService.decide(id, request, currentUser.id(), currentUser.role());
    }

    @Operation(summary = "Consulter l'historique d'un sinistre",
            description = "Retourne la chronologie des transitions de statuts et modifications.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historique retourné"),
            @ApiResponse(responseCode = "401", description = "Jeton JWT absent ou invalide",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Accès refusé (autre client)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Sinistre introuvable",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public List<HistoryResponse> history(@Parameter(description = "ID du sinistre") @PathVariable Long id) {
        return claimService.history(id, currentUser.id(), currentUser.role());
    }
}
