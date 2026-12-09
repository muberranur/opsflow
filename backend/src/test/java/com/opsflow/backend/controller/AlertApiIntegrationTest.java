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
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sağlık kontrolünden alarm üretimi (FR-08) ve alarm yaşam döngüsü (FR-09).
 * Testlerde failureThreshold = 2: tek DOWN alarm üretmez, ikinci ardışık DOWN üretir.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AlertApiIntegrationTest {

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
                                {"name": "alert-%s", "environment": "PRODUCTION", "healthUrl": "%s"}
                                """.formatted(UUID.randomUUID().toString().substring(0, 8),
                                server.url(path))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void check(long serviceId) throws Exception {
        mockMvc.perform(post("/api/services/{id}/health-check", serviceId).with(auth.operator()))
                .andExpect(status().isOk());
    }

    private void changeUrl(long serviceId, String path) throws Exception {
        mockMvc.perform(patch("/api/services/{id}", serviceId).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"healthUrl\": \"%s\"}".formatted(server.url(path))))
                .andExpect(status().isOk());
    }

    // Servisin (tek) alarmının ID'si
    private long downAlert(long serviceId) throws Exception {
        String body = mockMvc.perform(get("/api/alerts").param("serviceId", "" + serviceId)
                        .with(auth.viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.content[0].id")).longValue();
    }

    private long serviceWithDownAlert() throws Exception {
        long serviceId = createService("/fail");
        check(serviceId);
        check(serviceId);
        return serviceId;
    }

    @Test
    void consecutiveFailuresRaiseCriticalAlertAndRecoveryResolvesIt() throws Exception {
        long serviceId = createService("/fail");

        // Tek başarısız kontrol: alarm yok (geçici hata olabilir)
        check(serviceId);
        mockMvc.perform(get("/api/alerts").param("serviceId", "" + serviceId).with(auth.viewer()))
                .andExpect(jsonPath("$.content", hasSize(0)));

        // İkinci ardışık DOWN: CRITICAL alarm
        check(serviceId);
        // Üçüncü: aynı sorun için ikinci alarm açılmaz
        check(serviceId);
        long alertId = downAlert(serviceId);

        mockMvc.perform(get("/api/alerts/{id}", alertId).with(auth.viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.source").value("HEALTH_CHECK"))
                .andExpect(jsonPath("$.status").value("OPEN"));

        // Servis düzelince alarm otomatik çözülür
        changeUrl(serviceId, "/ok");
        check(serviceId);

        mockMvc.perform(get("/api/alerts/{id}", alertId).with(auth.viewer()))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt", notNullValue()))
                .andExpect(jsonPath("$.resolvedBy", nullValue()));
    }

    @Test
    void slowServiceRaisesWarning() throws Exception {
        long serviceId = createService("/slow");
        check(serviceId);

        mockMvc.perform(get("/api/alerts").param("serviceId", "" + serviceId)
                        .param("active", "true").with(auth.viewer()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].severity").value("WARNING"));
    }

    @Test
    void alertLifecycleAcknowledgeThenResolve() throws Exception {
        long alertId = downAlert(serviceWithDownAlert());

        // Viewer değiştiremez
        mockMvc.perform(patch("/api/alerts/{id}", alertId).with(auth.viewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACKNOWLEDGED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/alerts/{id}", alertId).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACKNOWLEDGED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.acknowledgedBy").value(auth.userId(
                        com.opsflow.backend.entity.Role.OPERATOR)));

        // Onaylanmış alarm tekrar onaylanamaz
        mockMvc.perform(patch("/api/alerts/{id}", alertId).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACKNOWLEDGED\"}"))
                .andExpect(status().isConflict());

        // Yeniden açılamaz
        mockMvc.perform(patch("/api/alerts/{id}", alertId).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"OPEN\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/alerts/{id}", alertId).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"RESOLVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedBy", notNullValue()));

        mockMvc.perform(patch("/api/alerts/{id}", alertId).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"RESOLVED\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/audit-events").param("entityType", "ALERT")
                        .param("entityId", "" + alertId).with(auth.admin()))
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void incidentCanBeOpenedFromAlertOnlyOnce() throws Exception {
        long alertId = downAlert(serviceWithDownAlert());

        String body = mockMvc.perform(post("/api/alerts/{id}/incident", alertId).with(auth.operator()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString();
        long incidentId = ((Number) JsonPath.read(body, "$.id")).longValue();

        mockMvc.perform(get("/api/alerts/{id}", alertId).with(auth.viewer()))
                .andExpect(jsonPath("$.incidentId").value(incidentId))
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        mockMvc.perform(post("/api/alerts/{id}/incident", alertId).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"İkinci deneme\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void disablingServiceResolvesItsHealthAlerts() throws Exception {
        long serviceId = serviceWithDownAlert();
        long alertId = downAlert(serviceId);

        mockMvc.perform(patch("/api/services/{id}", serviceId).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\": false}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/alerts/{id}", alertId).with(auth.viewer()))
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    void unknownAlertIs404() throws Exception {
        mockMvc.perform(get("/api/alerts/{id}", 999_999).with(auth.viewer()))
                .andExpect(status().isNotFound());
    }
}
