package com.opsflow.backend.service.health;

import com.opsflow.backend.config.HealthCheckProperties;
import com.opsflow.backend.repository.HealthCheckRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Periyodik görevler. opsflow.health-check.enabled=false ile kapatılabilir (testlerde kapalı).
 */
@Component
@ConditionalOnProperty(prefix = "opsflow.health-check", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class HealthCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckScheduler.class);

    private final HealthCheckService healthCheckService;
    private final HealthCheckRepository healthCheckRepository;
    private final HealthCheckProperties properties;

    public HealthCheckScheduler(HealthCheckService healthCheckService,
                                HealthCheckRepository healthCheckRepository,
                                HealthCheckProperties properties) {
        this.healthCheckService = healthCheckService;
        this.healthCheckRepository = healthCheckRepository;
        this.properties = properties;
    }

    // fixedDelay: bir tur bitmeden yenisi başlamaz (yavaş servisler turları üst üste bindirmez)
    @Scheduled(initialDelayString = "10s", fixedDelayString = "${opsflow.health-check.interval:30s}")
    public void runHealthChecks() {
        healthCheckService.checkAllEnabled();
    }

    // Her gece 03:00'te eski kontrol kayıtlarını sil
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeOldHealthChecks() {
        int deleted = healthCheckRepository.deleteOlderThan(
                LocalDateTime.now().minus(properties.retention()));
        log.info("Eski sağlık kontrolü kayıtları silindi: {}", deleted);
    }
}
