package com.opsflow.backend.service.health;

import com.opsflow.backend.entity.HealthCheck;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.MonitoredService;
import com.opsflow.backend.repository.HealthCheckRepository;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Servislerin sağlık kontrolünü yapar ve sonucu kaydeder.
 * HTTP isteği transaction DIŞINDA yapılır: yavaş bir servis veritabanı bağlantısını
 * saniyelerce meşgul etmemeli. Sonuç kısa bir transaction'da yazılır.
 */
@Service
public class HealthCheckService {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckService.class);

    private final MonitoredServiceRepository serviceRepository;
    private final HealthCheckRepository healthCheckRepository;
    private final HealthProbe probe;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate transaction;

    public HealthCheckService(MonitoredServiceRepository serviceRepository,
                              HealthCheckRepository healthCheckRepository,
                              HealthProbe probe,
                              ApplicationEventPublisher eventPublisher,
                              PlatformTransactionManager transactionManager) {
        this.serviceRepository = serviceRepository;
        this.healthCheckRepository = healthCheckRepository;
        this.probe = probe;
        this.eventPublisher = eventPublisher;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    // Tüm aktif servisleri paralel kontrol eder (her biri ayrı sanal thread'de)
    public void checkAllEnabled() {

        List<MonitoredService> services = serviceRepository.findByEnabledTrue();
        if (services.isEmpty()) {
            return;
        }

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (MonitoredService service : services) {
                executor.submit(() -> checkSafely(service.getId(), service.getHealthUrl()));
            }
        } // try-with-resources: tüm kontroller bitene kadar bekler
    }

    // Tek bir servisi hemen kontrol eder (manuel tetikleme)
    public HealthStatus check(Long serviceId, String healthUrl) {
        HealthProbe.ProbeResult result = probe.probe(healthUrl);
        record(serviceId, result);
        return result.status();
    }

    private void checkSafely(Long serviceId, String healthUrl) {
        try {
            check(serviceId, healthUrl);
        } catch (RuntimeException e) {
            // Bir servisin kontrolündeki hata diğerlerini etkilememeli (NFR-03)
            log.error("Sağlık kontrolü kaydedilemedi: serviceId={}", serviceId, e);
        }
    }

    private void record(Long serviceId, HealthProbe.ProbeResult result) {

        // Kontrol sürerken servis silinmiş veya pasife alınmış olabilir
        transaction.executeWithoutResult(status ->
                serviceRepository.findById(serviceId)
                        .filter(MonitoredService::isEnabled)
                        .ifPresent(service -> apply(service, result)));
    }

    private void apply(MonitoredService service, HealthProbe.ProbeResult result) {

        LocalDateTime now = LocalDateTime.now();
        HealthStatus previous = service.getHealthStatus();

        healthCheckRepository.save(new HealthCheck(service.getId(), result.status(),
                result.httpStatus(), result.responseTimeMs(), truncate(result.error()), now));

        service.applyCheckResult(result.status(), result.responseTimeMs(),
                truncate(result.error()), now);

        if (previous != result.status()) {
            if (result.status() == HealthStatus.DOWN) {
                log.warn("Servis durumu değişti: service={} {} -> {} error=\"{}\"",
                        service.getName(), previous, result.status(), result.error());
            } else {
                log.info("Servis durumu değişti: service={} {} -> {}",
                        service.getName(), previous, result.status());
            }
        }

        // Aynı transaction'da yayınlanır: dinleyicinin yazdıkları (ör. alarm) da
        // kontrol sonucuyla birlikte kaydedilir veya birlikte geri alınır
        eventPublisher.publishEvent(new HealthCheckCompletedEvent(
                service.getId(), service.getName(), previous, result.status(),
                service.getConsecutiveFailures(), result.responseTimeMs(), result.error()));
    }

    private static String truncate(String text) {
        return text == null || text.length() <= 500 ? text : text.substring(0, 497) + "...";
    }
}
