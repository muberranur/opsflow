package com.opsflow.backend.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Canlı demo modu: örnek veri yüklenir, şifresiz demo girişi OPERATOR yetkisi verir.
 * Ayrı bir bellek içi veritabanı kullanır; diğer testlerin verisine karışmaz.
 */
@SpringBootTest(properties = {
        "opsflow.demo.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:opsflow-demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class DemoModeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private String demoToken() throws Exception {
        String body = mockMvc.perform(post("/api/auth/demo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("OPERATOR"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    @Test
    void healthEndpointIsPublicAndReportsDemoMode() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.demo").value(true));
    }

    @Test
    void demoDataIsSeededAndVisibleToDemoUser() throws Exception {
        String token = demoToken();

        mockMvc.perform(get("/api/services").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));

        mockMvc.perform(get("/api/incidents").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[*].status", hasItem("CLOSED")))
                .andExpect(jsonPath("$.content[*].status", hasItem("IN_PROGRESS")));

        mockMvc.perform(get("/api/alerts").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThan(0)));

        mockMvc.perform(get("/api/slo").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));

        mockMvc.perform(get("/api/backups/summary").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void demoUserCannotManageUsers() throws Exception {
        mockMvc.perform(post("/api/users").header("Authorization", demoToken())
                        .contentType("application/json")
                        .content("""
                                {"name": "x", "email": "x@test.local", "password": "password123", "role": "ADMIN"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/slo/1").header("Authorization", demoToken()))
                .andExpect(status().isForbidden());
    }
}
