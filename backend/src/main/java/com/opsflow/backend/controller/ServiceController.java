package com.opsflow.backend.controller;

import com.opsflow.backend.dto.CreateServiceRequest;
import com.opsflow.backend.dto.ServiceHealthResponse;
import com.opsflow.backend.dto.ServiceResponse;
import com.opsflow.backend.dto.UpdateServiceRequest;
import com.opsflow.backend.entity.Environment;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.ServiceCatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Yetkiler (SecurityConfig): okuma herkes, ekleme/düzenleme Admin,
 * manuel sağlık kontrolü Admin/Operator.
 */
@RestController
@RequestMapping("/api/services")
public class ServiceController {

    private final ServiceCatalogService catalogService;

    public ServiceController(ServiceCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    // ?environment=PRODUCTION&status=DOWN&enabled=true&q=payment
    @GetMapping
    public ResponseEntity<List<ServiceResponse>> searchServices(
            @RequestParam(required = false) Environment environment,
            @RequestParam(required = false) HealthStatus status,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) String q) {

        return ResponseEntity.ok(catalogService.searchServices(environment, status, enabled, q));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ServiceResponse> getService(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.getService(id));
    }

    @PostMapping
    public ResponseEntity<ServiceResponse> createService(
            @Valid @RequestBody CreateServiceRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createService(request, currentUser));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ServiceResponse> updateService(
            @PathVariable Long id,
            @Valid @RequestBody UpdateServiceRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.ok(catalogService.updateService(id, request, currentUser));
    }

    // Son sağlık durumu, 24 saatlik kullanılabilirlik ve son kontroller
    @GetMapping("/{id}/health")
    public ResponseEntity<ServiceHealthResponse> getHealth(
            @PathVariable Long id,
            @RequestParam(defaultValue = "20") int limit) {

        return ResponseEntity.ok(catalogService.getHealth(id, limit));
    }

    // Periyodik turu beklemeden hemen kontrol et
    @PostMapping("/{id}/health-check")
    public ResponseEntity<ServiceHealthResponse> checkNow(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.checkNow(id));
    }
}
