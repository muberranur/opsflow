package com.opsflow.backend.dto;

import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.AuditEvent;
import java.time.LocalDateTime;

public record AuditEventResponse(
        Long id,
        Long actorId,
        String actorEmail,
        AuditAction action,
        String entityType,
        Long entityId,
        String details,
        LocalDateTime createdAt
) {

    public static AuditEventResponse from(AuditEvent event) {
        return new AuditEventResponse(
                event.getId(),
                event.getActorId(),
                event.getActorEmail(),
                event.getAction(),
                event.getEntityType(),
                event.getEntityId(),
                event.getDetails(),
                event.getCreatedAt()
        );
    }
}
