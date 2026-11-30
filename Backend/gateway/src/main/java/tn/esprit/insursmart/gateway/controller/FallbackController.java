package tn.esprit.insursmart.gateway.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class FallbackController {

    @RequestMapping("/fallback/contract")
    public ResponseEntity<Map<String, Object>> contractFallback() {
        return ResponseEntity.ok(Map.of(
                "message", "Service Contrat temporairement indisponible",
                "degraded", true));
    }

    @RequestMapping("/fallback/client")
    public ResponseEntity<Map<String, Object>> clientFallback() {
        return ResponseEntity.ok(Map.of(
                "message", "Service Client temporairement indisponible",
                "degraded", true));
    }

    @RequestMapping("/fallback/claim")
    public ResponseEntity<Map<String, Object>> claimFallback() {
        return ResponseEntity.ok(Map.of(
                "message", "Service Sinistre temporairement indisponible",
                "degraded", true));
    }

    @RequestMapping("/fallback/compensation")
    public ResponseEntity<Map<String, Object>> compensationFallback() {
        return ResponseEntity.ok(Map.of(
                "message", "Service de compensation temporairement indisponible",
                "degraded", true));
    }
}