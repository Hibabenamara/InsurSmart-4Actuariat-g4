package tn.esprit.insursmart.client_service.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.insursmart.client_service.dto.ClientResponse;
import tn.esprit.insursmart.client_service.entity.ClientStatus;
import tn.esprit.insursmart.client_service.service.ClientService;

@RestController
@RequestMapping("/internal/clients")
@RequiredArgsConstructor
public class InternalClientController {

    private final ClientService clientService;

    // 1. Récupérer le profil complet via le keycloakUserId (utilisé par contract-service / claim-service)
    @GetMapping("/{keycloakUserId}")
    public ResponseEntity<ClientResponse> getByKeycloakUserId(@PathVariable String keycloakUserId) {
        return ResponseEntity.ok(clientService.getByKeycloakUserId(keycloakUserId));
    }

    // 2. Récupérer le profil complet via l'ID technique (Long)
    @GetMapping("/id/{id}")
    public ResponseEntity<ClientResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(clientService.getById(id));
    }

    // 3. Vérifier rapidement si un client existe et a le statut ACTIVE
    @GetMapping("/{keycloakUserId}/exists")
    public ResponseEntity<Boolean> isClientActive(@PathVariable String keycloakUserId) {
        ClientResponse client = clientService.getByKeycloakUserId(keycloakUserId);
        return ResponseEntity.ok(client.getStatus() == ClientStatus.ACTIVE);
    }
}