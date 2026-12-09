package com.opsflow.backend.controller;

import com.opsflow.backend.dto.AlertmanagerWebhook;
import com.opsflow.backend.dto.BackupRecordResponse;
import com.opsflow.backend.dto.CreateBackupRecordRequest;
import com.opsflow.backend.dto.RestoreTestRequest;
import com.opsflow.backend.dto.UpdateBackupRecordRequest;
import com.opsflow.backend.service.BackupService;
import com.opsflow.backend.service.alert.AlertmanagerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Makineden makineye uç noktalar. JWT yerine entegrasyon token'ı ister:
 *   Authorization: Token <INTEGRATION_TOKEN>
 * Token kontrolü IntegrationTokenVerifier interceptor'ında yapılır (WebConfig).
 */
@RestController
@RequestMapping("/api/integrations")
public class IntegrationController {

    private final AlertmanagerService alertmanagerService;
    private final BackupService backupService;

    public IntegrationController(AlertmanagerService alertmanagerService,
                                 BackupService backupService) {
        this.alertmanagerService = alertmanagerService;
        this.backupService = backupService;
    }

    // Prometheus Alertmanager webhook_config hedefi
    @PostMapping("/alertmanager")
    public ResponseEntity<AlertmanagerService.Result> alertmanager(
            @RequestBody AlertmanagerWebhook webhook) {

        return ResponseEntity.ok(alertmanagerService.process(webhook));
    }

    // Yedekleme betiğinin sonuç bildirimi
    @PostMapping("/backups")
    public ResponseEntity<BackupRecordResponse> backup(
            @Valid @RequestBody CreateBackupRecordRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED).body(backupService.record(request, null));
    }

    // Geri yükleme tatbikatı sonucu
    @PostMapping("/backups/{id}/restore-test")
    public ResponseEntity<BackupRecordResponse> restoreTest(
            @PathVariable Long id,
            @Valid @RequestBody RestoreTestRequest request) {

        return ResponseEntity.ok(backupService.update(id, new UpdateBackupRecordRequest(
                null, null, null, null, request.succeeded(), request.notes()), null));
    }
}
