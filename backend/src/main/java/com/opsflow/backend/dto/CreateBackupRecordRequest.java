package com.opsflow.backend.dto;

import com.opsflow.backend.entity.BackupStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Yedekleme betiği veya kullanıcı tarafından bildirilen yedekleme çalışması.
 */
public record CreateBackupRecordRequest(
        @NotBlank(message = "Yedekleme hedefi boş olamaz.")
        @Size(max = 100, message = "Yedekleme hedefi en fazla 100 karakter olabilir.")
        String target,

        @NotNull(message = "Durum belirtilmelidir.")
        BackupStatus status,

        @NotNull(message = "Başlangıç zamanı belirtilmelidir.")
        LocalDateTime startedAt,

        LocalDateTime finishedAt,

        @PositiveOrZero(message = "Boyut negatif olamaz.")
        Long sizeBytes,

        @Size(max = 500, message = "Konum en fazla 500 karakter olabilir.")
        String location,

        @Size(max = 2000, message = "Mesaj en fazla 2000 karakter olabilir.")
        String message
) {
}
