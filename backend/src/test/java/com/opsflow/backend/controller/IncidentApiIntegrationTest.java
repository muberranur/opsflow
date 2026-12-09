package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import com.opsflow.backend.dto.CreateUserRequest;
import com.opsflow.backend.entity.Role;
import com.opsflow.backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Incident API'sinin uçtan uca testi: controller + service + JPA (H2).
 * İstekler Operator (veya silme için Admin) rolüyle yapılır.
 */
@SpringBootTest
@AutoConfigureMockMvc
class IncidentApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    private long assigneeId;

    static RequestPostProcessor asRole(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    static RequestPostProcessor operator() {
        return asRole("OPERATOR");
    }

    @BeforeEach
    void createAssignee() {
        assigneeId = userService.createUser(new CreateUserRequest(
                "Nöbetçi", "oncall-" + UUID.randomUUID() + "@test.local",
                "password123", Role.OPERATOR)).id();
    }

    private long createIncident(String json) throws Exception {
        String body = mockMvc.perform(post("/api/incidents").with(operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void createStartsAsOpenWithTimestamps() throws Exception {
        mockMvc.perform(post("/api/incidents").with(operator())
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
        mockMvc.perform(post("/api/incidents").with(operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Test", "priority": "LOW", "assigneeId": 999999}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createRejectsBlankTitle() throws Exception {
        mockMvc.perform(post("/api/incidents").with(operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": " ", "priority": "HIGH"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title", notNullValue()));
    }

    @Test
    void createRejectsUnknownPriority() throws Exception {
        mockMvc.perform(post("/api/incidents").with(operator())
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

        mockMvc.perform(patch("/api/incidents/{id}", id).with(operator())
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

        mockMvc.perform(patch("/api/incidents/{id}", id).with(operator())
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

        mockMvc.perform(patch("/api/incidents/{id}", id).with(operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "   "}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownIdReturns404() throws Exception {
        mockMvc.perform(get("/api/incidents/{id}", 999_999).with(operator()))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/incidents/{id}", 999_999).with(operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/incidents/{id}", 999_999).with(asRole("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCanDeleteIncident() throws Exception {
        long id = createIncident("""
                {"title": "Silinecek", "priority": "LOW"}
                """);

        mockMvc.perform(delete("/api/incidents/{id}", id).with(asRole("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/incidents/{id}", id).with(operator()))
                .andExpect(status().isNotFound());
    }
}
