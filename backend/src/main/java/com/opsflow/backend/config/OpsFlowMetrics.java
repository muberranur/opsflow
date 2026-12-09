package com.opsflow.backend.config;

import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertStatus;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.entity.MonitoredService;
import com.opsflow.backend.repository.AlertRepository;
import com.opsflow.backend.repository.BackupRecordRepository;
import com.opsflow.backend.repository.IncidentRepository;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.MultiGauge;
import io.micrometer.core.instrument.Tags;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/**
 * OpsFlow'a özgü Prometheus metrikleri (FR-05). Prometheus bunlarla alarm kuralı yazabilir:
 *
 *   opsflow_service_up{service, environment}                 1 = ayakta, 0 = down
 *   opsflow_service_response_time_seconds{service, environment}
 *   opsflow_incidents_open                                    açık incident sayısı
 *   opsflow_alerts_active{severity}                           aktif alarm sayısı
 *   opsflow_backup_last_success_timestamp_seconds{target}     son başarılı yedek (Unix zamanı)
 *
 * Servis metrikleri veritabanından periyodik yenilenir; pasife alınan veya henüz
 * kontrol edilmemiş (UNKNOWN) servisler yanlış alarm üretmesin diye listelenmez.
 */
@Component
public class OpsFlowMetrics {

    private final MonitoredServiceRepository serviceRepository;
    private final BackupRecordRepository backupRepository;
    private final MultiGauge serviceUp;
    private final MultiGauge serviceResponseTime;
    private final MultiGauge backupLastSuccess;

    public OpsFlowMetrics(MeterRegistry registry,
                          MonitoredServiceRepository serviceRepository,
                          IncidentRepository incidentRepository,
                          AlertRepository alertRepository,
                          BackupRecordRepository backupRepository) {
        this.serviceRepository = serviceRepository;
        this.backupRepository = backupRepository;

        this.serviceUp = MultiGauge.builder("opsflow.service.up")
                .description("İzlenen servis ayakta mı (1) değil mi (0)")
                .register(registry);

        this.serviceResponseTime = MultiGauge.builder("opsflow.service.response.time")
                .description("Son sağlık kontrolünün yanıt süresi")
                .baseUnit("seconds")
                .register(registry);

        Gauge.builder("opsflow.incidents.open",
                        incidentRepository, repo -> repo.countByStatusIn(IncidentStatus.OPEN_STATUSES))
                .description("Açık (OPEN/ACKNOWLEDGED/IN_PROGRESS) incident sayısı")
                .register(registry);

        for (AlertSeverity severity : AlertSeverity.values()) {
            Gauge.builder("opsflow.alerts.active", alertRepository,
                            repo -> repo.countBySeverityAndStatusIn(severity, AlertStatus.ACTIVE))
                    .description("Aktif (OPEN/ACKNOWLEDGED) alarm sayısı")
                    .tag("severity", severity.name().toLowerCase(Locale.ROOT))
                    .register(registry);
        }

        this.backupLastSuccess = MultiGauge.builder("opsflow.backup.last.success.timestamp")
                .description("Son başarılı yedeğin bitiş zamanı (Unix saniye)")
                .baseUnit("seconds")
                .register(registry);
    }

    @Scheduled(initialDelayString = "5s", fixedDelayString = "15s")
    public void refreshServiceMetrics() {

        List<MonitoredService> checked = serviceRepository.findByEnabledTrue().stream()
                .filter(s -> s.getHealthStatus() != HealthStatus.UNKNOWN)
                .toList();

        serviceUp.register(checked.stream()
                .map(s -> MultiGauge.Row.of(tags(s), s.getHealthStatus().isAvailable() ? 1 : 0))
                .toList(), true);

        serviceResponseTime.register(checked.stream()
                .filter(s -> s.getLastResponseTimeMs() != null)
                .map(s -> MultiGauge.Row.of(tags(s), s.getLastResponseTimeMs() / 1000.0))
                .toList(), true);

        backupLastSuccess.register(backupRepository.findLastSuccessPerTarget().stream()
                .map(last -> MultiGauge.Row.of(Tags.of("target", last.getTarget()),
                        last.getFinishedAt().atZone(ZoneId.systemDefault()).toEpochSecond()))
                .toList(), true);
    }

    private static Tags tags(MonitoredService service) {
        // Locale.ROOT: Türkçe sistemde "PRODUCTION" -> "productıon" olmasın
        return Tags.of("service", service.getName(),
                "environment", service.getEnvironment().name().toLowerCase(Locale.ROOT));
    }
}
