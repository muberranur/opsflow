package com.opsflow.backend.dto;

import com.opsflow.backend.entity.Environment;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.MonitoredService;
import java.time.LocalDateTime;

public record ServiceResponse(
        Long id,
        String name,
        Environment environment,
        String healthUrl,
        String ownerTeam,
        String description,
        boolean enabled,
        HealthStatus healthStatus,
        LocalDateTime lastCheckedAt,
        Long lastResponseTimeMs,
        String lastError,
        int consecutiveFailures,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static ServiceResponse from(MonitoredService service) {
        return new ServiceResponse(
                service.getId(),
                service.getName(),
                service.getEnvironment(),
                service.getHealthUrl(),
                service.getOwnerTeam(),
                service.getDescription(),
                service.isEnabled(),
                service.getHealthStatus(),
                service.getLastCheckedAt(),
                service.getLastResponseTimeMs(),
                service.getLastError(),
                service.getConsecutiveFailures(),
                service.getCreatedAt(),
                service.getUpdatedAt()
        );
    }
}
