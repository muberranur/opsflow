package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import com.opsflow.backend.TestAuth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static com.opsflow.backend.TestAuth.ADMIN_EMAIL;
import static com.opsflow.backend.TestAuth.ADMIN_PASSWORD;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Giriş (FR-01), rol kontrolü (FR-02, NFR-02), kullanıcı yönetimi ve audit (FR-13) testleri.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthAndAccessIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestAuth auth;

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private long createUser(String role, String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/users").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Test", "email": "%s", "password": "%s", "role": "%s"}
                                """.formatted(email, password, role)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.local";
    }

    // --- Giriş ---

    @Test
    void demoLoginIsDisabledOutsideDemoMode() throws Exception {
        mockMvc.perform(post("/api/auth/demo"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demo").value(false));
    }

    @Test
    void bootstrapAdminCanLoginAndUseRealToken() throws Exception {
        String token = login(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void loginIsCaseInsensitiveForEmail() throws Exception {
        login("ADMIN@Test.Local", ADMIN_PASSWORD);
    }

    @Test
    void wrongPasswordReturns401WithGenericMessage() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "yanlis-sifre"}
                                """.formatted(ADMIN_EMAIL)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-posta veya şifre hatalı."));
    }

    @Test
    void unknownEmailReturnsSameMessageAsWrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "yok@test.local", "password": "whatever123"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-posta veya şifre hatalı."));
    }

    @Test
    void disabledUserCannotLogin() throws Exception {
        String email = uniqueEmail();
        long id = createUser("OPERATOR", email, "password123");

        mockMvc.perform(patch("/api/users/{id}", id).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enabled": false}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "password123"}
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void responsesNeverContainPasswordOrHash() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/users").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Test", "email": "%s", "password": "password123", "role": "VIEWER"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString("password123"))))
                .andExpect(content().string(not(containsString("bcrypt"))));

        login(email, "password123");
    }

    // --- Kimlik doğrulama zorunluluğu ---

    @Test
    void requestsWithoutTokenReturn401() throws Exception {
        mockMvc.perform(get("/api/incidents"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", notNullValue()));
    }

    @Test
    void invalidTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/incidents").header("Authorization", "Bearer gecersiz.token.degeri"))
                .andExpect(status().isUnauthorized());
    }

    // --- Rol kontrolü ---

    @Test
    void viewerCanReadButCannotModify() throws Exception {
        mockMvc.perform(get("/api/incidents").with(auth.viewer()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/incidents").with(auth.viewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Test", "priority": "LOW"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/incidents/1").with(auth.viewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void operatorCannotDeleteIncidents() throws Exception {
        mockMvc.perform(delete("/api/incidents/1").with(auth.operator()))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminCanManageUsers() throws Exception {
        mockMvc.perform(get("/api/users").with(auth.operator()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users").with(auth.viewer()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "X", "email": "%s", "password": "password123", "role": "ADMIN"}
                                """.formatted(uniqueEmail())))
                .andExpect(status().isForbidden());
    }

    // --- Kullanıcı yönetimi kuralları ---

    @Test
    void duplicateEmailReturns409() throws Exception {
        String email = uniqueEmail();
        createUser("VIEWER", email, "password123");

        mockMvc.perform(post("/api/users").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Test", "email": "%s", "password": "password123", "role": "VIEWER"}
                                """.formatted(email.toUpperCase())))
                .andExpect(status().isConflict());
    }

    @Test
    void shortPasswordIsRejected() throws Exception {
        mockMvc.perform(post("/api/users").with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Test", "email": "%s", "password": "kisa", "role": "VIEWER"}
                                """.formatted(uniqueEmail())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password", notNullValue()));
    }

    @Test
    void lastActiveAdminCannotBeDemoted() throws Exception {
        long adminId = auth.userId(com.opsflow.backend.entity.Role.ADMIN);

        mockMvc.perform(patch("/api/users/{id}", adminId).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "VIEWER"}
                                """))
                .andExpect(status().isConflict());
    }

    // --- Audit kaydı (FR-13) ---

    @Test
    void criticalActionsAreAudited() throws Exception {
        String email = uniqueEmail();
        long userId = createUser("OPERATOR", email, "password123");

        mockMvc.perform(get("/api/audit-events").with(auth.admin())
                        .param("entityType", "USER")
                        .param("entityId", String.valueOf(userId))
                        .param("action", "USER_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].actorId").value(auth.userId(com.opsflow.backend.entity.Role.ADMIN)))
                .andExpect(jsonPath("$.content[0].details", containsString(email)));
    }

    @Test
    void failedLoginIsAuditedEvenThoughRequestFails() throws Exception {
        String email = uniqueEmail();
        createUser("VIEWER", email, "password123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "wrong-password"}
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/audit-events").with(auth.admin())
                        .param("action", "LOGIN_FAILED"))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.content[0].details", containsString(email)));
    }

    @Test
    void passwordIsNeverWrittenToAuditLog() throws Exception {
        long id = createUser("VIEWER", uniqueEmail(), "password123");

        mockMvc.perform(patch("/api/users/{id}", id).with(auth.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password": "new-secret-pass"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/audit-events").with(auth.admin())
                        .param("entityId", String.valueOf(id))
                        .param("action", "USER_UPDATED"))
                .andExpect(jsonPath("$.content[0].details").value("password reset"))
                .andExpect(content().string(not(containsString("new-secret-pass"))));
    }

    @Test
    void onlyAdminCanReadAuditLog() throws Exception {
        mockMvc.perform(get("/api/audit-events").with(auth.operator()))
                .andExpect(status().isForbidden());
    }
}
