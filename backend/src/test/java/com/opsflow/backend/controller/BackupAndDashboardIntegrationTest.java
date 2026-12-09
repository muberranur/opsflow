package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import com.opsflow.backend.TestAuth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Yedekleme kayıtları (FR-15) ve Overview özeti.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BackupAndDashboardIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestAuth auth;

    private long record(String target, String status, String startedAt, String finishedAt)
            throws Exception {
        String finished = finishedAt == null ? "" : ", \"finishedAt\": \"" + finishedAt + "\"";
        String body = mockMvc.perform(post("/api/backups").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"target": "%s", "status": "%s", "startedAt": "%s"%s}
                                """.formatted(target, status, startedAt, finished)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void summaryShowsLastRunLastSuccessAndRestoreTest() throws Exception {
        String target = "pg-" + UUID.randomUUID().toString().substring(0, 8);

        long success = record(target, "SUCCEEDED", "2026-12-08T02:00:00", "2026-12-08T02:05:00");
        record(target, "FAILED", "2026-12-09T02:00:00", "2026-12-09T02:00:10");

        mockMvc.perform(patch("/api/backups/{id}", success).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"restoreSucceeded\": true, \"restoreNotes\": \"Test DB'ye geri yüklendi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restoreSucceeded").value(true))
                .andExpect(jsonPath("$.restoreTestedAt").exists());

        String summary = mockMvc.perform(get("/api/backups/summary").with(auth.viewer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // Filtre ifadesi her zaman liste döner (bu hedef için tek eleman)
        String base = "$[?(@.target == '" + target + "')]";
        List<String> lastRunStatus = JsonPath.read(summary, base + ".lastRun.status");
        List<Integer> lastSuccessId = JsonPath.read(summary, base + ".lastSuccess.id");
        List<Integer> lastRestoreTestId = JsonPath.read(summary, base + ".lastRestoreTest.id");

        assertThat(lastRunStatus).containsExactly("FAILED");
        assertThat(lastSuccessId).containsExactly((int) success);
        assertThat(lastRestoreTestId).containsExactly((int) success);
    }

    @Test
    void backupRulesAndPermissions() throws Exception {
        String target = "pg-" + UUID.randomUUID().toString().substring(0, 8);

        // Viewer kayıt ekleyemez
        mockMvc.perform(post("/api/backups").with(auth.viewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\": \"x\", \"status\": \"SUCCEEDED\", \"startedAt\": \"2026-12-09T02:00:00\"}"))
                .andExpect(status().isForbidden());

        // Bitiş başlangıçtan önce olamaz
        mockMvc.perform(post("/api/backups").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"target": "x", "status": "SUCCEEDED",
                                 "startedAt": "2026-12-09T02:00:00", "finishedAt": "2026-12-09T01:00:00"}
                                """))
                .andExpect(status().isBadRequest());

        // Başarısız yedek için geri yükleme testi kaydedilemez
        long failed = record(target, "FAILED", "2026-12-09T02:00:00", "2026-12-09T02:00:10");
        mockMvc.perform(patch("/api/backups/{id}", failed).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"restoreSucceeded\": true}"))
                .andExpect(status().isConflict());

        // RUNNING kayıt sonuçlandırılabilir; bitiş zamanı otomatik dolar
        long running = record(target, "RUNNING", "2026-12-09T03:00:00", null);
        mockMvc.perform(patch("/api/backups/{id}", running).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"SUCCEEDED\", \"sizeBytes\": 2048}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.finishedAt").exists());

        mockMvc.perform(get("/api/backups").param("target", target)
                        .param("status", "SUCCEEDED").with(auth.viewer()))
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    void dashboardSummaryHasAllSections() throws Exception {
        mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Dashboard testi\", \"priority\": \"CRITICAL\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/dashboard/summary").with(auth.viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors", hasSize(0)))
                .andExpect(jsonPath("$.services.byStatus.HEALTHY").exists())
                .andExpect(jsonPath("$.alerts.activeBySeverity.CRITICAL").exists())
                .andExpect(jsonPath("$.alerts.recentActive").isArray())
                .andExpect(jsonPath("$.incidents.openByPriority.CRITICAL").isNumber())
                .andExpect(jsonPath("$.slo").isMap())
                .andExpect(jsonPath("$.backups").isArray())
                .andExpect(jsonPath("$.generatedAt").exists());
    }

    @Test
    void dashboardRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isUnauthorized());
    }
}
