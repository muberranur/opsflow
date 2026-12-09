package com.opsflow.backend.service.alert;

import com.opsflow.backend.config.HealthCheckProperties;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertSource;
import com.opsflow.backend.service.health.HealthCheckCompletedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Sağlık kontrolü sonuçlarından eşik temelli alarm üretir (FR-08):
 *   - failureThreshold kadar ardışık DOWN  -> CRITICAL
 *   - DEGRADED (yavaş yanıt)               -> WARNING
 *   - servis düzelince ilgili alarmlar otomatik çözülür
 * Tek bir başarısız kontrol alarm üretmez (geçici ağ hatasında yanlış alarm olmasın).
 *
 * Kontrolle aynı transaction'da çalışır: alarm kaydı ve kontrol sonucu birlikte kaydedilir.
 */
@Component
public class HealthAlertListener {

    private final AlertService alertService;
    private final int failureThreshold;

    public HealthAlertListener(AlertService alertService, HealthCheckProperties properties) {
        this.alertService = alertService;
        this.failureThreshold = Math.max(1, properties.failureThreshold());
    }

    static String downFingerprint(Long serviceId) {
        return "health:" + serviceId + ":down";
    }

    static String degradedFingerprint(Long serviceId) {
        return "health:" + serviceId + ":degraded";
    }

    @EventListener
    public void onHealthCheck(HealthCheckCompletedEvent event) {

        Long id = event.serviceId();
        LocalDateTime now = LocalDateTime.now();

        switch (event.currentStatus()) {
            case DOWN -> {
                alertService.resolveIfActive(degradedFingerprint(id), now);
                if (event.consecutiveFailures() >= failureThreshold) {
                    alertService.raise(downFingerprint(id), AlertSource.HEALTH_CHECK,
                            AlertSeverity.CRITICAL,
                            event.serviceName() + " servisi erişilemiyor",
                            event.consecutiveFailures() + " ardışık sağlık kontrolü başarısız. "
                                    + "Son hata: " + event.error(),
                            id, now);
                }
            }
            case DEGRADED -> {
                alertService.resolveIfActive(downFingerprint(id), now);
                alertService.raise(degradedFingerprint(id), AlertSource.HEALTH_CHECK,
                        AlertSeverity.WARNING,
                        event.serviceName() + " servisi yavaş yanıt veriyor",
                        "Sağlık kontrolü yanıt süresi: " + event.responseTimeMs() + " ms",
                        id, now);
            }
            case HEALTHY -> {
                alertService.resolveIfActive(downFingerprint(id), now);
                alertService.resolveIfActive(degradedFingerprint(id), now);
            }
            case UNKNOWN -> {
                // Kontrol edilmemiş servis için alarm üretilmez
            }
        }
    }
}
