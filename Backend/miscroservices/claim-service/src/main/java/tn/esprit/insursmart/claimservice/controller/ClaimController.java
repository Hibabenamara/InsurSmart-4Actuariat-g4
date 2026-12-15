package tn.esprit.insursmart.claimservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import tn.esprit.insursmart.claimservice.config.ClaimSettings;
import tn.esprit.insursmart.claimservice.dto.ClaimRequest;
import tn.esprit.insursmart.claimservice.dto.ClaimResponse;
import tn.esprit.insursmart.claimservice.dto.DecisionRequest;
import tn.esprit.insursmart.claimservice.dto.DocumentResponse;
import tn.esprit.insursmart.claimservice.dto.HistoryResponse;
import tn.esprit.insursmart.claimservice.dto.ReviewRequest;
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
@SecurityRequirement(name = "bearerAuth")
public class ClaimController {

    private final ClaimService claimService;
    private final CurrentUser currentUser;
    private final ClaimSettings settings;

    @Value("${server.port}")
    private String port;

    /** Ouvert : sert a la demo Gateway / Eureka, et au message du Config Server. */
    @GetMapping("/hello")
    public String hello() {
        return settings.welcomeMessage() + " on port " + port;
    }

    /** 201 | 400 | 401 | 404 | 409 | 503 */
    @PostMapping
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public ResponseEntity<ClaimResponse> create(@Valid @RequestBody ClaimRequest request) {
        ClaimResponse created = claimService.create(request, currentUser.id());
        return ResponseEntity.created(URI.create("/api/claims/" + created.id())).body(created);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public List<ClaimResponse> list() {
        return claimService.list(currentUser.id(), currentUser.role());
    }

    /** 200 | 401 | 403 | 404 */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public ClaimResponse get(@PathVariable Long id) {
        return claimService.get(id, currentUser.id(), currentUser.role());
    }

    /** 201 | 400 | 401 | 403 | 404 | 409 | 413 */
    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public DocumentResponse upload(@PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return claimService.addDocument(id, file, currentUser.id(), currentUser.role());
    }

    /** 200 | 401 | 403 | 404 | 409  (PENDING -> UNDER_REVIEW) */
    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public ClaimResponse review(@PathVariable Long id, @Valid @RequestBody(required = false) ReviewRequest request) {
        return claimService.review(id, request == null ? null : request.comment(), currentUser.id(), currentUser.role());
    }

    /** 200 | 400 | 401 | 403 | 404 | 409  (UNDER_REVIEW -> APPROVED | REJECTED) */
    @PatchMapping("/{id}/decision")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public ClaimResponse decision(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return claimService.decide(id, request, currentUser.id(), currentUser.role());
    }

    /** 200 | 401 | 403 | 404 */
    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('CLIENT','AGENT','ADMIN')")
    public List<HistoryResponse> history(@PathVariable Long id) {
        return claimService.history(id, currentUser.id(), currentUser.role());
    }
}
