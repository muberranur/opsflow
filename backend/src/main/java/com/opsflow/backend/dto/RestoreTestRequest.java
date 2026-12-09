package com.opsflow.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Geri yükleme tatbikatı sonucu (scripts/restore-test.sh bildirir).
 */
public record RestoreTestRequest(
        @NotNull(message = "Sonuç (succeeded) belirtilmelidir.")
        Boolean succeeded,
        @Size(max = 2000, message = "Not en fazla 2000 karakter olabilir.")
        String notes
) {
}
