package com.opsflow.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * opsflow.health-check.* ayarları.
 *
 * @param enabled            periyodik kontroller çalışsın mı (testlerde kapalı)
 * @param interval           iki kontrol turu arasındaki süre
 * @param timeout            tek bir HTTP isteği için zaman aşımı
 * @param degradedThreshold  bu süreden yavaş 2xx yanıtlar DEGRADED sayılır
 * @param failureThreshold   kaç ardışık DOWN sonucunda alarm üretilir
 * @param retention          kontrol geçmişinin saklanma süresi
 */
@ConfigurationProperties(prefix = "opsflow.health-check")
public record HealthCheckProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("30s") Duration interval,
        @DefaultValue("5s") Duration timeout,
        @DefaultValue("1s") Duration degradedThreshold,
        @DefaultValue("2") int failureThreshold,
        @DefaultValue("30d") Duration retention
) {
}
