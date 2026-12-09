package com.opsflow.backend.dto;

/**
 * Hedef başına yedekleme özeti (FR-15): son çalışma, son başarılı çalışma, son geri yükleme testi.
 */
public record BackupSummaryResponse(
        String target,
        BackupRecordResponse lastRun,
        BackupRecordResponse lastSuccess,
        // Son başarılı yedekten bu yana geçen süre (saat); hiç yoksa null
        Double hoursSinceLastSuccess,
        BackupRecordResponse lastRestoreTest
) {
}
