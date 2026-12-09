package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import com.opsflow.backend.StubHttpServer;
import com.opsflow.backend.TestAuth;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SLO tanımları ve SLI / hata bütçesi hesabı (FR-12).
 */
@SpringBootTest
@AutoConfigureMockMvc
class SloApiIntegrationTest {

    private static StubHttpServer server;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestAuth auth;

    @BeforeAll
    static void startServer() {
        server = StubHttpServer.start();
    }

    @AfterAll
    static void stopServer() {
        server.close();
    }

    private long createService(String path) throws Exception {
        String body = mockMvc.perform(post("/api/services").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "slo-%s", "environment": "STAGING", "healthUrl": "%s"}
                                """.formatted(UUID.randomUUID().toString().substring(0, 8),
                                server.url(path))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void checks(long serviceId, String path, int count) throws Exception {
        mockMvc.perform(patch("/api/services/{id}", serviceId).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"healthUrl\": \"%s\"}".formatted(server.url(path))))
                .andExpect(status().isOk());
        for (int i = 0; i < count; i++) {
            mockMvc.perform(post("/api/services/{id}/health-check", serviceId).with(auth.operator()))
                    .andExpect(status().isOk());
        }
    }

    private long createSlo(long serviceId, String json) throws Exception {
        String body = mockMvc.perform(post("/api/slo").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.formatted(serviceId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void newSloWithoutChecksHasNoData() throws Exception {
        long serviceId = createService("/ok");
        long sloId = createSlo(serviceId, """
                {"serviceId": %d, "name": "Erişilebilirlik", "sliType": "AVAILABILITY",
                 "targetPercent": 99.5, "windowDays": 7}
                """);

        mockMvc.perform(get("/api/slo/{id}", sloId).with(auth.viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceName").exists())
                .andExpect(jsonPath("$.measurement.state").value("NO_DATA"))
                .andExpect(jsonPath("$.measurement.sliPercent").doesNotExist());
    }

    @Test
    void availabilitySliAndErrorBudgetAreCalculated() throws Exception {
        long serviceId = createService("/ok");
        checks(serviceId, "/ok", 3);
        checks(serviceId, "/fail", 1);

        // 3/4 = %75 < %99 -> BREACHED, bütçe negatif
        long strict = createSlo(serviceId, """
                {"serviceId": %d, "name": "Sıkı", "sliType": "AVAILABILITY",
                 "targetPercent": 99, "windowDays": 7}
                """);
        mockMvc.perform(get("/api/slo/{id}", strict).with(auth.viewer()))
                .andExpect(jsonPath("$.measurement.totalChecks").value(4))
                .andExpect(jsonPath("$.measurement.goodChecks").value(3))
                .andExpect(jsonPath("$.measurement.sliPercent").value(75.0))
                .andExpect(jsonPath("$.measurement.state").value("BREACHED"))
                .andExpect(jsonPath("$.measurement.errorBudgetRemainingPercent").value(-2400.0));

        // %75 >= %70; izin verilen kötü %30, gerçek %25 -> kalan bütçe %16.7 -> AT_RISK
        long loose = createSlo(serviceId, """
                {"serviceId": %d, "name": "Gevşek", "sliType": "AVAILABILITY",
                 "targetPercent": 70, "windowDays": 7}
                """);
        mockMvc.perform(get("/api/slo/{id}", loose).with(auth.viewer()))
                .andExpect(jsonPath("$.measurement.state").value("AT_RISK"))
                .andExpect(jsonPath("$.measurement.errorBudgetRemainingPercent").value(16.667));

        mockMvc.perform(get("/api/slo").param("serviceId", "" + serviceId).with(auth.viewer()))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void latencySliCountsOnlyFastResponses() throws Exception {
        long serviceId = createService("/ok");
        checks(serviceId, "/ok", 2);
        checks(serviceId, "/slow", 2);

        long sloId = createSlo(serviceId, """
                {"serviceId": %d, "name": "Gecikme", "sliType": "LATENCY",
                 "targetPercent": 50, "windowDays": 1, "latencyThresholdMs": 300}
                """);

        // Hızlı 2 / toplam 4 = %50; hedef %50 -> sınırda ama karşılanıyor, bütçe tükenmiş
        mockMvc.perform(get("/api/slo/{id}", sloId).with(auth.viewer()))
                .andExpect(jsonPath("$.measurement.goodChecks").value(2))
                .andExpect(jsonPath("$.measurement.sliPercent").value(50.0))
                .andExpect(jsonPath("$.measurement.state").value("AT_RISK"));
    }

    @Test
    void validationAndPermissions() throws Exception {
        long serviceId = createService("/ok");

        // Gecikme SLO'su eşik ister
        mockMvc.perform(post("/api/slo").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceId": %d, "name": "x", "sliType": "LATENCY",
                                 "targetPercent": 99, "windowDays": 7}
                                """.formatted(serviceId)))
                .andExpect(status().isBadRequest());

        // Pencere, kontrol geçmişinin saklanma süresini (30 gün) aşamaz
        mockMvc.perform(post("/api/slo").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceId": %d, "name": "x", "sliType": "AVAILABILITY",
                                 "targetPercent": 99, "windowDays": 60}
                                """.formatted(serviceId)))
                .andExpect(status().isBadRequest());

        // Hedef %100 olamaz (hata bütçesi sıfır olur)
        mockMvc.perform(post("/api/slo").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceId": %d, "name": "x", "sliType": "AVAILABILITY",
                                 "targetPercent": 100, "windowDays": 7}
                                """.formatted(serviceId)))
                .andExpect(status().isBadRequest());

        // Operator SLO tanımlayamaz
        mockMvc.perform(post("/api/slo").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceId": %d, "name": "x", "sliType": "AVAILABILITY",
                                 "targetPercent": 99, "windowDays": 7}
                                """.formatted(serviceId)))
                .andExpect(status().isForbidden());

        long sloId = createSlo(serviceId, """
                {"serviceId": %d, "name": "Aynı ad", "sliType": "AVAILABILITY",
                 "targetPercent": 99, "windowDays": 7}
                """);

        mockMvc.perform(post("/api/slo").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceId": %d, "name": "Aynı ad", "sliType": "AVAILABILITY",
                                 "targetPercent": 95, "windowDays": 7}
                                """.formatted(serviceId)))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/slo/{id}", sloId).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetPercent\": 95.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetPercent").value(95.5));

        mockMvc.perform(delete("/api/slo/{id}", sloId).with(auth.admin()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/slo/{id}", sloId).with(auth.viewer()))
                .andExpect(status().isNotFound());
    }
}
