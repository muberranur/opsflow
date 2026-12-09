package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import com.opsflow.backend.TestAuth;
import com.opsflow.backend.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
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

    @Autowired
    private TestAuth auth;

    private long createIncident(String json) throws Exception {
        String body = mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void createStartsAsOpenWithTimestamps() throws Exception {
        long assigneeId = auth.userId(Role.OPERATOR);

        mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "API yavaş", "priority": "HIGH", "assigneeId": %d}
                                """.formatted(assigneeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.assigneeId").value(assigneeId))
                .andExpect(jsonPath("$.startedAt", notNullValue()))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.resolvedAt", nullValue()));
    }

    @Test
    void createRejectsUnknownAssignee() throws Exception {
        mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Test", "priority": "LOW", "assigneeId": 999999}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRejectsBlankTitle() throws Exception {
        mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": " ", "priority": "HIGH"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title", notNullValue()));
    }

    @Test
    void createRejectsUnknownPriority() throws Exception {
        mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Test", "priority": "URGENT"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchUpdatesOnlyGivenFields() throws Exception {
        long assigneeId = auth.userId(Role.OPERATOR);
        long id = createIncident("""
                {"title": "Disk dolu", "description": "/var %95", "priority": "MEDIUM"}
                """);

        mockMvc.perform(patch("/api/incidents/{id}", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "ACKNOWLEDGED", "assigneeId": %d}
                                """.formatted(assigneeId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.assigneeId").value(assigneeId))
                .andExpect(jsonPath("$.title").value("Disk dolu"))
                .andExpect(jsonPath("$.description").value("/var %95"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void resolvingSetsResolvedAt() throws Exception {
        long id = createIncident("""
                {"title": "Servis down", "priority": "CRITICAL"}
                """);

        mockMvc.perform(patch("/api/incidents/{id}", id).with(auth.operator())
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

        mockMvc.perform(patch("/api/incidents/{id}", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "   "}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownIdReturns404() throws Exception {
        mockMvc.perform(get("/api/incidents/{id}", 999_999).with(auth.operator()))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/incidents/{id}", 999_999).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/incidents/{id}", 999_999).with(auth.admin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCanDeleteIncident() throws Exception {
        long id = createIncident("""
                {"title": "Silinecek", "priority": "LOW"}
                """);

        mockMvc.perform(delete("/api/incidents/{id}", id).with(auth.admin()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/incidents/{id}", id).with(auth.operator()))
                .andExpect(status().isNotFound());
    }

    // --- Filtreleme ve sayfalama (FR-14) ---

    @Test
    void listIsPagedAndFilterable() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        createIncident("""
                {"title": "Filtre %s veritabanı", "priority": "CRITICAL"}
                """.formatted(tag));
        createIncident("""
                {"title": "Filtre %s disk", "priority": "LOW"}
                """.formatted(tag));
        createIncident("""
                {"title": "Filtre %s ağ", "priority": "CRITICAL"}
                """.formatted(tag));

        // Metin araması büyük/küçük harf duyarsız
        mockMvc.perform(get("/api/incidents").with(auth.viewer())
                        .param("q", "FILTRE " + tag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content", hasSize(3)));

        mockMvc.perform(get("/api/incidents").with(auth.viewer())
                        .param("q", tag)
                        .param("priority", "CRITICAL"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].priority", everyItem(is("CRITICAL"))));

        mockMvc.perform(get("/api/incidents").with(auth.viewer())
                        .param("q", tag)
                        .param("size", "2"))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.size").value(2));
    }

    @Test
    void likeWildcardsInSearchAreTreatedLiterally() throws Exception {
        mockMvc.perform(get("/api/incidents").with(auth.viewer())
                        .param("q", "%%%_nothing-matches-this_%%%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }
}
