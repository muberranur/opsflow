package com.opsflow.backend.controller;

import com.opsflow.backend.dto.CreateIncidentRequest;
import com.opsflow.backend.dto.IncidentResponse;
import com.opsflow.backend.dto.PageResponse;
import com.opsflow.backend.dto.UpdateIncidentRequest;
import com.opsflow.backend.entity.IncidentPriority;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    // Filtreli liste: ?status=OPEN&priority=HIGH&assigneeId=3&q=disk&page=0&size=20
    @GetMapping
    public ResponseEntity<PageResponse<IncidentResponse>> searchIncidents(
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentPriority priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + PageResponse.DEFAULT_SIZE) int size) {

        return ResponseEntity.ok(
                incidentService.searchIncidents(status, priority, assigneeId, q, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncidentResponse> getIncident(@PathVariable Long id) {
        return ResponseEntity.ok(incidentService.getIncident(id));
    }

    @PostMapping
    public ResponseEntity<IncidentResponse> createIncident(
            @Valid @RequestBody CreateIncidentRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(incidentService.createIncident(request, currentUser));
    }

    // Kısmi güncelleme (yalnızca gönderilen alanlar değişir)
    @PatchMapping("/{id}")
    public ResponseEntity<IncidentResponse> updateIncident(
            @PathVariable Long id,
            @Valid @RequestBody UpdateIncidentRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.ok(incidentService.updateIncident(id, request, currentUser));
    }

    // Yalnızca Admin (SecurityConfig)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteIncident(@PathVariable Long id, CurrentUser currentUser) {
        incidentService.deleteIncident(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}
