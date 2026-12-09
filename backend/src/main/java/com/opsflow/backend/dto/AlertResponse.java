package com.opsflow.backend.dto;

import com.opsflow.backend.entity.Alert;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertSource;
import com.opsflow.backend.entity.AlertStatus;

import java.time.LocalDateTime;

public record AlertResponse(
        Long id,
        AlertSource source,
        AlertSeverity severity,
        AlertStatus status,
        String title,
        String message,
        Long serviceId,
        Long incidentId,
        LocalDateTime startedAt,
        LocalDateTime acknowledgedAt,
        Long acknowledgedBy,
        LocalDateTime resolvedAt,
        Long resolvedBy,
        LocalDateTime updatedAt
) {

    public static AlertResponse from(Alert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getSource(),
                alert.getSeverity(),
                alert.getStatus(),
                alert.getTitle(),
                alert.getMessage(),
                alert.getServiceId(),
                alert.getIncidentId(),
                alert.getStartedAt(),
                alert.getAcknowledgedAt(),
                alert.getAcknowledgedBy(),
                alert.getResolvedAt(),
                alert.getResolvedBy(),
                alert.getUpdatedAt()
        );
    }
}
