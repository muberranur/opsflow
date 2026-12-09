package com.opsflow.backend.controller;

import com.opsflow.backend.dto.CreateSloRequest;
import com.opsflow.backend.dto.SloResponse;
import com.opsflow.backend.dto.UpdateSloRequest;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.SloService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Okuma herkes; tanım ekleme/değiştirme/silme yalnızca Admin (SecurityConfig).
 */
@RestController
@RequestMapping("/api/slo")
public class SloController {

    private final SloService sloService;

    public SloController(SloService sloService) {
        this.sloService = sloService;
    }

    // Tüm SLO'lar ve güncel ölçümleri; ?serviceId=3
    @GetMapping
    public ResponseEntity<List<SloResponse>> list(@RequestParam(required = false) Long serviceId) {
        return ResponseEntity.ok(sloService.list(serviceId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SloResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(sloService.get(id));
    }

    @PostMapping
    public ResponseEntity<SloResponse> create(@Valid @RequestBody CreateSloRequest request,
                                              CurrentUser currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sloService.create(request, currentUser));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<SloResponse> update(@PathVariable Long id,
                                              @Valid @RequestBody UpdateSloRequest request,
                                              CurrentUser currentUser) {
        return ResponseEntity.ok(sloService.update(id, request, currentUser));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, CurrentUser currentUser) {
        sloService.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}
