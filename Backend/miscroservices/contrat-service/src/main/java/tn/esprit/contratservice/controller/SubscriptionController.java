package tn.esprit.contratservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.contratservice.dto.*;
import tn.esprit.contratservice.entity.SubscriptionStatus;
import tn.esprit.contratservice.security.CurrentUser;
import tn.esprit.contratservice.service.SubscriptionService;


import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final CurrentUser currentUser;

    @PostMapping
    public ResponseEntity<SubscriptionResponse> create(@Valid @RequestBody SubscriptionCreateRequest req) {
        SubscriptionResponse created = subscriptionService.create(req, currentUser.id(), currentUser.role());
        return ResponseEntity.created(URI.create("/api/subscriptions/" + created.id())).body(created);
    }

    @GetMapping
    public List<SubscriptionResponse> getAll(@RequestParam(required = false) SubscriptionStatus status) {
        return subscriptionService.listByStatus(status, currentUser.role());
    }

    @GetMapping("/me")
    public List<SubscriptionResponse> getMine() {
        return subscriptionService.listMine(currentUser.id());
    }

    @GetMapping("/{id}")
    public SubscriptionResponse getById(@PathVariable Long id) {
        return subscriptionService.get(id, currentUser.id(), currentUser.role());
    }

    @PutMapping("/{id}")
    public SubscriptionResponse update(@PathVariable Long id, @Valid @RequestBody SubscriptionCreateRequest req) {
        return subscriptionService.update(id, req, currentUser.id(), currentUser.role());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        subscriptionService.delete(id, currentUser.id(), currentUser.role());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/decision")
    public SubscriptionResponse decide(@PathVariable Long id, @Valid @RequestBody SubscriptionDecisionRequest req) {
        return subscriptionService.decide(id, req, currentUser.role());
    }
}