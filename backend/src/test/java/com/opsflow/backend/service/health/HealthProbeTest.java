package com.opsflow.backend.service.health;

import com.opsflow.backend.StubHttpServer;
import com.opsflow.backend.config.HealthCheckProperties;
import com.opsflow.backend.entity.HealthStatus;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class HealthProbeTest {

    private static StubHttpServer server;
    private static HealthProbe probe;

    @BeforeAll
    static void setUp() {
        server = StubHttpServer.start();
        probe = new HealthProbe(new HealthCheckProperties(
                true, Duration.ofSeconds(30), Duration.ofSeconds(2),
                Duration.ofMillis(300), 2, Duration.ofDays(7)));
    }

    @AfterAll
    static void tearDown() {
        server.close();
    }

    @Test
    void fastSuccessIsHealthy() {
        HealthProbe.ProbeResult result = probe.probe(server.url("/ok"));

        assertThat(result.status()).isEqualTo(HealthStatus.HEALTHY);
        assertThat(result.httpStatus()).isEqualTo(200);
        assertThat(result.error()).isNull();
    }

    @Test
    void slowSuccessIsDegraded() {
        HealthProbe.ProbeResult result = probe.probe(server.url("/slow"));

        assertThat(result.status()).isEqualTo(HealthStatus.DEGRADED);
        assertThat(result.responseTimeMs()).isGreaterThanOrEqualTo(300);
    }

    @Test
    void errorStatusIsDown() {
        HealthProbe.ProbeResult result = probe.probe(server.url("/fail"));

        assertThat(result.status()).isEqualTo(HealthStatus.DOWN);
        assertThat(result.httpStatus()).isEqualTo(503);
        assertThat(result.error()).isEqualTo("HTTP 503");
    }

    @Test
    void unreachableHostIsDown() {
        // 1 numaralı port ayrıcalıklıdır ve üzerinde servis çalışmaz: bağlantı reddedilir
        HealthProbe.ProbeResult result = probe.probe("http://127.0.0.1:1/health");

        assertThat(result.status()).isEqualTo(HealthStatus.DOWN);
        assertThat(result.httpStatus()).isNull();
        assertThat(result.error()).startsWith("Bağlantı hatası");
    }

    @Test
    void timeoutIsDown() {
        HealthProbe shortTimeout = new HealthProbe(new HealthCheckProperties(
                true, Duration.ofSeconds(30), Duration.ofMillis(200),
                Duration.ofMillis(100), 2, Duration.ofDays(7)));

        HealthProbe.ProbeResult result = shortTimeout.probe(server.url("/slow"));

        assertThat(result.status()).isEqualTo(HealthStatus.DOWN);
        assertThat(result.error()).startsWith("Zaman aşımı");
    }
}
