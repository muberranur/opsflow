package com.opsflow.backend.dto;

import com.opsflow.backend.entity.BackupStatus;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * PATCH: RUNNING kaydı sonuçlandırmak veya geri yükleme testini kaydetmek için.
 * restoreSucceeded gönderilirse geri yükleme testi şimdi yapılmış sayılır.
 */
public record UpdateBackupRecordRequest(
        BackupStatus status,
        LocalDateTime finishedAt,
        @PositiveOrZero(message = "Boyut negatif olamaz.")
        Long sizeBytes,
        @Size(max = 2000, message = "Mesaj en fazla 2000 karakter olabilir.")
        String message,
        Boolean restoreSucceeded,
        @Size(max = 2000, message = "Not en fazla 2000 karakter olabilir.")
        String restoreNotes
) {
}
