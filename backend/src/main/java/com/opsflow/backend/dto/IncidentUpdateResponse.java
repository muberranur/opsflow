package com.opsflow.backend.dto;

import com.opsflow.backend.entity.IncidentUpdate;
import com.opsflow.backend.entity.IncidentUpdateType;

import java.time.LocalDateTime;

public record IncidentUpdateResponse(
        Long id,
        IncidentUpdateType type,
        String message,
        Long authorId,
        String authorEmail,
        LocalDateTime createdAt
) {

    public static IncidentUpdateResponse from(IncidentUpdate update) {
        return new IncidentUpdateResponse(update.getId(), update.getType(), update.getMessage(),
                update.getAuthorId(), update.getAuthorEmail(), update.getCreatedAt());
    }
}
