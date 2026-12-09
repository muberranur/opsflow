package com.opsflow.backend.config;

import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.entity.MonitoredService;
import com.opsflow.backend.repository.IncidentRepository;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.MultiGauge;
import io.micrometer.core.instrument.Tags;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * OpsFlow'a özgü Prometheus metrikleri (FR-05). Prometheus bunlarla alarm kuralı yazabilir:
 *
 *   opsflow_service_up{service, environment}                 1 = ayakta, 0 = down
 *   opsflow_service_response_time_seconds{service, environment}
 *   opsflow_incidents_open                                    açık incident sayısı
 *
 * Servis metrikleri veritabanından periyodik yenilenir; pasife alınan veya henüz
 * kontrol edilmemiş (UNKNOWN) servisler yanlış alarm üretmesin diye listelenmez.
 */
@Component
public class OpsFlowMetrics {

    private static final EnumSet<IncidentStatus> OPEN_STATUSES = EnumSet.of(
            IncidentStatus.OPEN, IncidentStatus.ACKNOWLEDGED, IncidentStatus.IN_PROGRESS);

    private final MonitoredServiceRepository serviceRepository;
    private final MultiGauge serviceUp;
    private final MultiGauge serviceResponseTime;

    public OpsFlowMetrics(MeterRegistry registry,
                          MonitoredServiceRepository serviceRepository,
                          IncidentRepository incidentRepository) {
        this.serviceRepository = serviceRepository;

        this.serviceUp = MultiGauge.builder("opsflow.service.up")
                .description("İzlenen servis ayakta mı (1) değil mi (0)")
                .register(registry);

        this.serviceResponseTime = MultiGauge.builder("opsflow.service.response.time")
                .description("Son sağlık kontrolünün yanıt süresi")
                .baseUnit("seconds")
                .register(registry);

        Gauge.builder("opsflow.incidents.open",
                        incidentRepository, repo -> repo.countByStatusIn(OPEN_STATUSES))
                .description("Açık (OPEN/ACKNOWLEDGED/IN_PROGRESS) incident sayısı")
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
    }

    private static Tags tags(MonitoredService service) {
        // Locale.ROOT: Türkçe sistemde "PRODUCTION" -> "productıon" olmasın
        return Tags.of("service", service.getName(),
                "environment", service.getEnvironment().name().toLowerCase(Locale.ROOT));
    }
}
