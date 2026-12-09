package com.opsflow.backend.dto;

import com.opsflow.backend.entity.AlertStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Alarm yaşam döngüsü (FR-09): status ACKNOWLEDGED veya RESOLVED olabilir.
 */
public record UpdateAlertRequest(
        @NotNull(message = "Yeni alarm durumu belirtilmelidir.")
        AlertStatus status
) {
}
