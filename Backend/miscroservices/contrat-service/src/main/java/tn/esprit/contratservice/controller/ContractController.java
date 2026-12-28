package tn.esprit.contratservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.contratservice.config.ContractSettings;
import tn.esprit.contratservice.dto.*;
import tn.esprit.contratservice.entity.ContractStatus;
import tn.esprit.contratservice.security.CurrentUser;
import tn.esprit.contratservice.service.ContractService;
import java.util.List;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractService contractService;
    private final CurrentUser currentUser;
    private final ContractSettings settings;

    @Value("${server.port:8082}")
    private String port;

    @GetMapping("/hello")
    public String hello() {
        return settings.welcomeMessage() + " on port " + port;
    }

    @GetMapping
    public List<ContractResponse> getAll(@RequestParam(required = false) ContractStatus status) {
        return contractService.listAll(status, currentUser.role());
    }

    @GetMapping("/client/{userId}")
    public List<ContractResponse> getByClient(@PathVariable String userId) {
        return contractService.listForClient(userId, currentUser.id(), currentUser.role());
    }

    @GetMapping("/{id}")
    public ContractResponse getById(@PathVariable Long id) {
        return contractService.get(id, currentUser.id(), currentUser.role());
    }

    @PutMapping("/{id}")
    public ContractResponse update(@PathVariable Long id, @Valid @RequestBody ContractUpdateRequest req) {
        return contractService.update(id, req, currentUser.role());
    }

    @PatchMapping("/{id}/status")
    public ContractResponse updateStatus(@PathVariable Long id, @Valid @RequestBody ContractStatusRequest req) {
        return contractService.updateStatus(id, req.status(), currentUser.role());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        contractService.delete(id, currentUser.role());
        return ResponseEntity.noContent().build();
    }
}