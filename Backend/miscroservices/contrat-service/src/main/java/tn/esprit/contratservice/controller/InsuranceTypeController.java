package tn.esprit.contratservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.contratservice.dto.InsuranceTypeRequest;
import tn.esprit.contratservice.dto.InsuranceTypeResponse;
import tn.esprit.contratservice.security.CurrentUser;
import tn.esprit.contratservice.service.CatalogueService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/insurance-types")
@RequiredArgsConstructor
public class InsuranceTypeController {

    private final CatalogueService catalogueService;
    private final CurrentUser currentUser;

    @GetMapping
    public List<InsuranceTypeResponse> getAll() {
        return catalogueService.list();
    }

    @GetMapping("/{id}")
    public InsuranceTypeResponse getById(@PathVariable Long id) {
        return catalogueService.get(id);
    }

    @PostMapping
    public ResponseEntity<InsuranceTypeResponse> create(@Valid @RequestBody InsuranceTypeRequest req) {
        InsuranceTypeResponse created = catalogueService.create(req, currentUser.role());
        return ResponseEntity.created(URI.create("/api/insurance-types/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public InsuranceTypeResponse update(@PathVariable Long id, @Valid @RequestBody InsuranceTypeRequest req) {
        return catalogueService.update(id, req, currentUser.role());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        catalogueService.delete(id, currentUser.role());
        return ResponseEntity.noContent().build();
    }
}