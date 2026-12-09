package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Incident API'sinin uçtan uca testi: controller + service + JPA (H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
class IncidentApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private long createIncident(String json) throws Exception {
        String body = mockMvc.perform(post("/api/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void createStartsAsOpenWithTimestamps() throws Exception {
        mockMvc.perform(post("/api/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "API yavaş", "priority": "HIGH", "assigneeId": 7}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.assigneeId").value(7))
                .andExpect(jsonPath("$.startedAt", notNullValue()))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.resolvedAt", nullValue()));
    }

    @Test
    void createRejectsBlankTitle() throws Exception {
        mockMvc.perform(post("/api/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": " ", "priority": "HIGH"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title", notNullValue()));
    }

    @Test
    void createRejectsUnknownPriority() throws Exception {
        mockMvc.perform(post("/api/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Test", "priority": "URGENT"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchUpdatesOnlyGivenFields() throws Exception {
        long id = createIncident("""
                {"title": "Disk dolu", "description": "/var %95", "priority": "MEDIUM"}
                """);

        mockMvc.perform(patch("/api/incidents/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "ACKNOWLEDGED", "assigneeId": 3}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.assigneeId").value(3))
                .andExpect(jsonPath("$.title").value("Disk dolu"))
                .andExpect(jsonPath("$.description").value("/var %95"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void resolvingSetsResolvedAt() throws Exception {
        long id = createIncident("""
                {"title": "Servis down", "priority": "CRITICAL"}
                """);

        mockMvc.perform(patch("/api/incidents/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "RESOLVED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAt", notNullValue()));
    }

    @Test
    void patchRejectsBlankTitle() throws Exception {
        long id = createIncident("""
                {"title": "Test", "priority": "LOW"}
                """);

        mockMvc.perform(patch("/api/incidents/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "   "}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownIdReturns404() throws Exception {
        mockMvc.perform(get("/api/incidents/{id}", 999_999))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/incidents/{id}", 999_999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/incidents/{id}", 999_999))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesIncident() throws Exception {
        long id = createIncident("""
                {"title": "Silinecek", "priority": "LOW"}
                """);

        mockMvc.perform(delete("/api/incidents/{id}", id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/incidents/{id}", id))
                .andExpect(status().isNotFound());
    }
}
