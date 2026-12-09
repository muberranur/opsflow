package com.opsflow.backend.controller;

import com.opsflow.backend.dto.BackupRecordResponse;
import com.opsflow.backend.dto.BackupSummaryResponse;
import com.opsflow.backend.dto.CreateBackupRecordRequest;
import com.opsflow.backend.dto.PageResponse;
import com.opsflow.backend.dto.UpdateBackupRecordRequest;
import com.opsflow.backend.entity.BackupStatus;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.BackupService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Okuma herkes; elle kayıt ve güncelleme Admin/Operator.
 * Otomatik bildirim için: POST /api/integrations/backups (entegrasyon token'ı).
 */
@RestController
@RequestMapping("/api/backups")
public class BackupController {

    private final BackupService backupService;

    public BackupController(BackupService backupService) {
        this.backupService = backupService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<BackupRecordResponse>> search(
            @RequestParam(required = false) String target,
            @RequestParam(required = false) BackupStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + PageResponse.DEFAULT_SIZE) int size) {

        return ResponseEntity.ok(backupService.search(target, status, page, size));
    }

    @GetMapping("/summary")
    public ResponseEntity<List<BackupSummaryResponse>> summary() {
        return ResponseEntity.ok(backupService.summary());
    }

    @PostMapping
    public ResponseEntity<BackupRecordResponse> record(
            @Valid @RequestBody CreateBackupRecordRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(backupService.record(request, currentUser));
    }

    // Sonuçlandırma veya geri yükleme testi: {"restoreSucceeded": true, "restoreNotes": "..."}
    @PatchMapping("/{id}")
    public ResponseEntity<BackupRecordResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBackupRecordRequest request,
            CurrentUser currentUser) {

        return ResponseEntity.ok(backupService.update(id, request, currentUser));
    }
}
