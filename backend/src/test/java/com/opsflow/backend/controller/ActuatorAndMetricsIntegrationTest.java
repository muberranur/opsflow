package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import com.opsflow.backend.StubHttpServer;
import com.opsflow.backend.TestAuth;
import com.opsflow.backend.config.OpsFlowMetrics;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Actuator uç noktaları ve OpsFlow metrikleri (FR-05).
 */
@SpringBootTest
@AutoConfigureMockMvc
class ActuatorAndMetricsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestAuth auth;

    @Autowired
    private MeterRegistry registry;

    @Autowired
    private OpsFlowMetrics metrics;

    @Test
    void healthEndpointIsPublicAndUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // Kubernetes liveness/readiness probe'ları için
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk());
    }

    @Test
    void openIncidentGaugeTracksIncidents() throws Exception {
        Gauge gauge = registry.find("opsflow.incidents.open").gauge();
        assertThat(gauge).isNotNull();
        double before = gauge.value();

        mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Metrik testi", "priority": "HIGH"}
                                """))
                .andExpect(status().isCreated());

        assertThat(gauge.value()).isEqualTo(before + 1);
        assertThat(registry.find("opsflow.incidents.created").tag("priority", "HIGH")
                .counter()).isNotNull();
    }

    @Test
    void serviceUpGaugeReflectsHealthChecks() throws Exception {
        try (StubHttpServer server = StubHttpServer.start()) {
            String name = "metric-" + UUID.randomUUID().toString().substring(0, 8);

            String body = mockMvc.perform(post("/api/services").with(auth.admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name": "%s", "environment": "PRODUCTION", "healthUrl": "%s"}
                                    """.formatted(name, server.url("/fail"))))
                    .andReturn().getResponse().getContentAsString();
            long id = ((Number) JsonPath.read(body, "$.id")).longValue();

            // Henüz kontrol edilmemiş servis metrik üretmez (yanlış alarm olmasın)
            metrics.refreshServiceMetrics();
            assertThat(registry.find("opsflow.service.up").tag("service", name).gauge()).isNull();

            mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()));
            metrics.refreshServiceMetrics();

            Gauge up = registry.find("opsflow.service.up")
                    .tags("service", name, "environment", "production").gauge();
            assertThat(up).isNotNull();
            assertThat(up.value()).isZero();
        }
    }
}
