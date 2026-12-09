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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Servis envanteri (FR-03) ve sağlık kontrolü (FR-04) testleri.
 * Sağlık kontrolleri gerçek HTTP ile yerel bir test sunucusuna yapılır.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ServiceApiIntegrationTest {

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

    private long createService(String name, String path) throws Exception {
        String body = mockMvc.perform(post("/api/services").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "environment": "STAGING",
                                 "healthUrl": "%s", "ownerTeam": "Platform"}
                                """.formatted(name, server.url(path))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private static String uniqueName() {
        return "svc-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    void newServiceStartsUnknown() throws Exception {
        long id = createService(uniqueName(), "/ok");

        mockMvc.perform(get("/api/services/{id}", id).with(auth.viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthStatus").value("UNKNOWN"))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void healthCheckMarksServiceHealthyAndRecordsHistory() throws Exception {
        long id = createService(uniqueName(), "/ok");

        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HEALTHY"))
                .andExpect(jsonPath("$.checks24h").value(1))
                .andExpect(jsonPath("$.availability24h").value(100.0))
                .andExpect(jsonPath("$.recentChecks", hasSize(1)))
                .andExpect(jsonPath("$.recentChecks[0].httpStatus").value(200));

        mockMvc.perform(get("/api/services/{id}", id).with(auth.viewer()))
                .andExpect(jsonPath("$.healthStatus").value("HEALTHY"))
                .andExpect(jsonPath("$.lastCheckedAt", notNullValue()));
    }

    @Test
    void failingServiceIsDownAndCountsConsecutiveFailures() throws Exception {
        long id = createService(uniqueName(), "/fail");

        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()));
        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()))
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.availability24h").value(0.0));

        mockMvc.perform(get("/api/services/{id}", id).with(auth.viewer()))
                .andExpect(jsonPath("$.healthStatus").value("DOWN"))
                .andExpect(jsonPath("$.consecutiveFailures").value(2))
                .andExpect(jsonPath("$.lastError").value("HTTP 503"));
    }

    @Test
    void availabilityReflectsMixedResults() throws Exception {
        long id = createService(uniqueName(), "/ok");
        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()));

        mockMvc.perform(patch("/api/services/{id}", id).with(auth.admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"healthUrl": "%s"}
                        """.formatted(server.url("/fail"))));
        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()))
                .andExpect(jsonPath("$.checks24h").value(2))
                .andExpect(jsonPath("$.availability24h").value(50.0));
    }

    @Test
    void recoveryResetsFailureCounter() throws Exception {
        long id = createService(uniqueName(), "/fail");
        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()));

        mockMvc.perform(patch("/api/services/{id}", id).with(auth.admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"healthUrl": "%s"}
                        """.formatted(server.url("/ok"))));
        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()));

        mockMvc.perform(get("/api/services/{id}", id).with(auth.viewer()))
                .andExpect(jsonPath("$.healthStatus").value("HEALTHY"))
                .andExpect(jsonPath("$.consecutiveFailures").value(0));
    }

    @Test
    void disabledServiceBecomesUnknownAndCannotBeChecked() throws Exception {
        long id = createService(uniqueName(), "/ok");
        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()));

        mockMvc.perform(patch("/api/services/{id}", id).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enabled": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.healthStatus").value("UNKNOWN"));

        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()))
                .andExpect(status().isConflict());
    }

    @Test
    void sameNameInSameEnvironmentIsRejected() throws Exception {
        String name = uniqueName();
        createService(name, "/ok");

        mockMvc.perform(post("/api/services").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "environment": "STAGING", "healthUrl": "http://x/health"}
                                """.formatted(name)))
                .andExpect(status().isConflict());

        // Farklı ortamda aynı ad serbest
        mockMvc.perform(post("/api/services").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "environment": "PRODUCTION", "healthUrl": "http://x/health"}
                                """.formatted(name)))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidHealthUrlIsRejected() throws Exception {
        mockMvc.perform(post("/api/services").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "x", "environment": "STAGING", "healthUrl": "ftp://x/health"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.healthUrl", notNullValue()));
    }

    @Test
    void filtersByStatusAndText() throws Exception {
        String team = "team-" + UUID.randomUUID().toString().substring(0, 8);
        String name = uniqueName();
        mockMvc.perform(post("/api/services").with(auth.admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s", "environment": "PRODUCTION",
                         "healthUrl": "%s", "ownerTeam": "%s"}
                        """.formatted(name, server.url("/fail"), team)));

        String body = mockMvc.perform(get("/api/services").with(auth.viewer()).param("q", team))
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$[0].id")).longValue();

        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.operator()));

        mockMvc.perform(get("/api/services").with(auth.viewer())
                        .param("q", team).param("status", "DOWN").param("environment", "PRODUCTION"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value(name));

        mockMvc.perform(get("/api/services").with(auth.viewer())
                        .param("q", team).param("status", "HEALTHY"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rolePermissions() throws Exception {
        long id = createService(uniqueName(), "/ok");

        mockMvc.perform(post("/api/services").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "x", "environment": "STAGING", "healthUrl": "http://x/h"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/services/{id}", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\": false}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/services/{id}/health-check", id).with(auth.viewer()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/services/{id}/health", id).with(auth.viewer()))
                .andExpect(status().isOk());
    }

    @Test
    void serviceChangesAreAudited() throws Exception {
        long id = createService(uniqueName(), "/ok");

        mockMvc.perform(get("/api/audit-events").with(auth.admin())
                        .param("entityType", "SERVICE")
                        .param("entityId", String.valueOf(id)))
                .andExpect(jsonPath("$.content[0].action").value("SERVICE_CREATED"));
    }
}
