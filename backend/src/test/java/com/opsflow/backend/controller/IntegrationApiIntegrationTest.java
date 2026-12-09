package com.opsflow.backend.controller;

import com.opsflow.backend.TestAuth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Makineden makineye uç noktalar: Alertmanager webhook'u ve yedekleme bildirimi.
 */
@SpringBootTest
@AutoConfigureMockMvc
class IntegrationApiIntegrationTest {

    private static final String TOKEN = "Token test-only-integration-token-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestAuth auth;

    private static String webhook(String status, String fingerprint, String severity,
                                  String serviceLabel) {
        return """
                {
                  "version": "4",
                  "status": "%1$s",
                  "receiver": "opsflow",
                  "alerts": [{
                    "status": "%1$s",
                    "labels": {"alertname": "HighErrorRate", "severity": "%3$s", "service": "%4$s"},
                    "annotations": {"summary": "Hata oranı yüksek", "description": "5xx oranı %%5 üstünde"},
                    "startsAt": "2026-12-09T10:00:00Z",
                    "endsAt": "%5$s",
                    "fingerprint": "%2$s"
                  }]
                }
                """.formatted(status, fingerprint, severity, serviceLabel,
                status.equals("resolved") ? "2026-12-09T10:30:00Z" : "0001-01-01T00:00:00Z");
    }

    @Test
    void requestsWithoutValidTokenAreRejectedBeforeBodyValidation() throws Exception {
        // Gövde geçersiz olsa da önce token kontrol edilir: 400 değil 401
        mockMvc.perform(post("/api/integrations/backups")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/integrations/alertmanager")
                        .header(HttpHeaders.AUTHORIZATION, "Token wrong-token-wrong-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"alerts\": []}"))
                .andExpect(status().isUnauthorized());

        // Kullanıcı JWT'si entegrasyon token'ı yerine geçmez
        mockMvc.perform(post("/api/integrations/alertmanager").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"alerts\": []}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void alertmanagerFiringAndResolvedAreMappedToAlerts() throws Exception {
        String serviceName = "am-" + UUID.randomUUID().toString().substring(0, 8);
        String body = mockMvc.perform(post("/api/services").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "environment": "PRODUCTION", "healthUrl": "http://127.0.0.1:9/x"}
                                """.formatted(serviceName)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long serviceId = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
        String fingerprint = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/integrations/alertmanager")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhook("firing", fingerprint, "critical", serviceName)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.raised").value(1));

        // Alertmanager aynı alarmı tekrar gönderir (repeat_interval): yeni kayıt açılmaz
        mockMvc.perform(post("/api/integrations/alertmanager")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhook("firing", fingerprint, "critical", serviceName)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/alerts").param("serviceId", "" + serviceId)
                        .param("source", "PROMETHEUS").with(auth.viewer()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].severity").value("CRITICAL"))
                .andExpect(jsonPath("$.content[0].title").value("Hata oranı yüksek"))
                .andExpect(jsonPath("$.content[0].status").value("OPEN"));

        mockMvc.perform(post("/api/integrations/alertmanager")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhook("resolved", fingerprint, "critical", serviceName)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolved").value(1));

        mockMvc.perform(get("/api/alerts").param("serviceId", "" + serviceId).with(auth.viewer()))
                .andExpect(jsonPath("$.content[0].status").value("RESOLVED"));
    }

    @Test
    void backupScriptCanReportResult() throws Exception {
        String target = "db-" + UUID.randomUUID().toString().substring(0, 8);

        String body = mockMvc.perform(post("/api/integrations/backups")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"target": "%s", "status": "SUCCEEDED",
                                 "startedAt": "2026-12-09T02:00:00", "finishedAt": "2026-12-09T02:01:30",
                                 "sizeBytes": 1048576, "location": "/backups/opsflow.dump"}
                                """.formatted(target)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durationSeconds").value(90))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();

        mockMvc.perform(post("/api/integrations/backups/{id}/restore-test", id)
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"succeeded\": true, \"notes\": \"12 tablo geri yüklendi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restoreSucceeded").value(true));

        mockMvc.perform(get("/api/backups").param("target", target).with(auth.viewer()))
                .andExpect(jsonPath("$.content", hasSize(1)));
    }
}
