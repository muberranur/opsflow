package com.opsflow.backend.dto;

import com.opsflow.backend.entity.HealthCheck;
import com.opsflow.backend.entity.HealthStatus;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Bir servisin güncel sağlık durumu, son 24 saatteki kullanılabilirlik oranı
 * ve son kontrollerin geçmişi (FR-04).
 *
 * availability24h: 0-100 arası yüzde; hiç kontrol yoksa null.
 */
public record ServiceHealthResponse(
        Long serviceId,
        String serviceName,
        HealthStatus status,
        LocalDateTime lastCheckedAt,
        Double availability24h,
        long checks24h,
        List<Check> recentChecks
) {

    public record Check(
            HealthStatus status,
            Integer httpStatus,
            Long responseTimeMs,
            String error,
            LocalDateTime checkedAt
    ) {

        public static Check from(HealthCheck check) {
            return new Check(check.getStatus(), check.getHttpStatus(),
                    check.getResponseTimeMs(), check.getError(), check.getCheckedAt());
        }
    }
}
