package com.opsflow.backend.dto;

import com.opsflow.backend.entity.SliType;
import com.opsflow.backend.entity.SloDefinition;

import java.time.LocalDateTime;

/**
 * SLO tanımı ve pencere içindeki güncel ölçüm.
 * Hedefler örnek/öğrenme amaçlıdır; gerçek bir SLA taahhüdü değildir.
 */
public record SloResponse(
        Long id,
        Long serviceId,
        String serviceName,
        String name,
        SliType sliType,
        double targetPercent,
        int windowDays,
        Long latencyThresholdMs,
        String description,
        Measurement measurement,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public enum State {
        // Pencerede hiç kontrol yok
        NO_DATA,
        // SLI hedefin üstünde, hata bütçesinin %25'inden fazlası duruyor
        MET,
        // SLI hedefin üstünde ama hata bütçesinin %25'inden azı kaldı
        AT_RISK,
        // SLI hedefin altında (hata bütçesi tükendi)
        BREACHED
    }

    /**
     * @param sliPercent                  iyi kontrol oranı (%); veri yoksa null
     * @param errorBudgetRemainingPercent kalan hata bütçesi (%); bütçe aşıldıysa negatif
     */
    public record Measurement(
            LocalDateTime windowStart,
            long totalChecks,
            long goodChecks,
            Double sliPercent,
            Double errorBudgetRemainingPercent,
            State state
    ) {
    }

    public static SloResponse from(SloDefinition slo, String serviceName, Measurement measurement) {
        return new SloResponse(slo.getId(), slo.getServiceId(), serviceName, slo.getName(),
                slo.getSliType(), slo.getTargetPercent(), slo.getWindowDays(),
                slo.getLatencyThresholdMs(), slo.getDescription(), measurement,
                slo.getCreatedAt(), slo.getUpdatedAt());
    }
}
