package com.opsflow.backend.controller;

import com.opsflow.backend.dto.AlertResponse;
import com.opsflow.backend.dto.CreateIncidentFromAlertRequest;
import com.opsflow.backend.dto.IncidentResponse;
import com.opsflow.backend.dto.PageResponse;
import com.opsflow.backend.dto.UpdateAlertRequest;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertSource;
import com.opsflow.backend.entity.AlertStatus;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.alert.AlertService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Okuma herkes; durum değiştirme ve incident açma Admin/Operator (SecurityConfig).
 */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<AlertResponse>> search(
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) AlertSeverity severity,
            @RequestParam(required = false) AlertSource source,
            @RequestParam(required = false) Long serviceId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + PageResponse.DEFAULT_SIZE) int size) {

        return ResponseEntity.ok(
                alertService.search(status, severity, source, serviceId, active, q, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AlertResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(alertService.get(id));
    }

    // {"status": "ACKNOWLEDGED"} veya {"status": "RESOLVED"}
    @PatchMapping("/{id}")
    public ResponseEntity<AlertResponse> changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAlertRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.ok(alertService.changeStatus(id, request.status(), currentUser));
    }

    @PostMapping("/{id}/incident")
    public ResponseEntity<IncidentResponse> createIncident(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CreateIncidentFromAlertRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(alertService.createIncident(id, request, currentUser));
    }
}
