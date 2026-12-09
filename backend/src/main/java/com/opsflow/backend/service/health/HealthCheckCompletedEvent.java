package com.opsflow.backend.service.health;

import com.opsflow.backend.entity.HealthStatus;

/**
 * Her sağlık kontrolünden sonra yayınlanır. Alarm ve metrik modülleri bunu dinler;
 * böylece health kontrolü onlara doğrudan bağımlı olmaz.
 */
public record HealthCheckCompletedEvent(
        Long serviceId,
        String serviceName,
        HealthStatus previousStatus,
        HealthStatus currentStatus,
        int consecutiveFailures,
        Long responseTimeMs,
        String error
) {

    public boolean statusChanged() {
        return previousStatus != currentStatus;
    }
}
