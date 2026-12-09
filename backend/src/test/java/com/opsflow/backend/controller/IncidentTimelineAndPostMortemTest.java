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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Incident zaman çizelgesi ve RCA/post-mortem (FR-10, FR-11).
 */
@SpringBootTest
@AutoConfigureMockMvc
class IncidentTimelineAndPostMortemTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestAuth auth;

    private long createIncident() throws Exception {
        String body = mockMvc.perform(post("/api/incidents").with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Ödeme servisi yanıt vermiyor\", \"priority\": \"HIGH\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void resolve(long id) throws Exception {
        mockMvc.perform(patch("/api/incidents/{id}", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"RESOLVED\", \"note\": \"Bağlantı havuzu büyütüldü.\"}"))
                .andExpect(status().isOk());
    }

    private static final String POSTMORTEM = """
            {
              "summary": "Ödeme servisi 25 dakika kesinti yaşadı.",
              "impact": "Ödemelerin %%40'ı başarısız oldu.",
              "rootCause": "Veritabanı bağlantı havuzu tükendi.",
              "resolution": "Havuz boyutu artırıldı, servis yeniden başlatıldı.",
              "lessonsLearned": "Havuz doluluk metriği alarmı yoktu.",
              "actionItems": [
                {"description": "Havuz doluluğu için alarm kuralı ekle", "ownerId": %d, "dueDate": "2026-12-31"},
                {"description": "Yük testi senaryosu yaz"}
              ]
            }
            """;

    @Test
    void timelineRecordsCreationChangesAndNotes() throws Exception {
        long id = createIncident();
        long operatorId = auth.userId(Role.OPERATOR);

        mockMvc.perform(patch("/api/incidents/{id}", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "IN_PROGRESS", "priority": "CRITICAL", "assigneeId": %d}
                                """.formatted(operatorId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/incidents/{id}/updates", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\": \"Loglarda bağlantı zaman aşımı görüldü.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("NOTE"))
                .andExpect(jsonPath("$.authorId").value(operatorId));

        resolve(id);

        mockMvc.perform(get("/api/incidents/{id}/updates", id).with(auth.viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[1].type").value("PRIORITY_CHANGE"))
                .andExpect(jsonPath("$[2].type").value("ASSIGNMENT"))
                .andExpect(jsonPath("$[3].type").value("STATUS_CHANGE"))
                .andExpect(jsonPath("$[4].type").value("NOTE"))
                .andExpect(jsonPath("$[5].message").value("Durum: IN_PROGRESS -> RESOLVED"))
                .andExpect(jsonPath("$[6].message").value("Bağlantı havuzu büyütüldü."));
    }

    @Test
    void viewerCannotAddNotesAndBlankNoteIsRejected() throws Exception {
        long id = createIncident();

        mockMvc.perform(post("/api/incidents/{id}/updates", id).with(auth.viewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\": \"deneme\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/incidents/{id}/updates", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\": \"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postMortemRequiresResolvedIncident() throws Exception {
        long id = createIncident();
        String body = POSTMORTEM.formatted(auth.userId(Role.OPERATOR));

        mockMvc.perform(put("/api/incidents/{id}/postmortem", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/incidents/{id}/postmortem", id).with(auth.viewer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void postMortemIsSavedWithTimelineAndCanBeUpdated() throws Exception {
        long id = createIncident();
        resolve(id);

        mockMvc.perform(post("/api/incidents/{id}/postmortem", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(POSTMORTEM.formatted(auth.userId(Role.OPERATOR))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rootCause").value("Veritabanı bağlantı havuzu tükendi."))
                .andExpect(jsonPath("$.actionItems", hasSize(2)))
                .andExpect(jsonPath("$.actionItems[0].dueDate").value("2026-12-31"))
                .andExpect(jsonPath("$.actionItems[1].done").value(false))
                .andExpect(jsonPath("$.incident.status").value("RESOLVED"))
                .andExpect(jsonPath("$.timeline", hasSize(3)));

        // Tekrar kaydetmek günceller (aksiyon listesi tamamen değişir)
        mockMvc.perform(put("/api/incidents/{id}/postmortem", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"impact": "Etki", "rootCause": "Kök neden", "resolution": "Çözüm",
                                 "actionItems": [{"description": "Tek aksiyon", "done": true}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionItems", hasSize(1)))
                .andExpect(jsonPath("$.actionItems[0].done").value(true));

        mockMvc.perform(get("/api/incidents/{id}/postmortem", id).with(auth.viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rootCause").value("Kök neden"))
                .andExpect(jsonPath("$.summary").doesNotExist());

        mockMvc.perform(get("/api/audit-events").param("action", "POSTMORTEM_SAVED")
                        .param("entityId", "" + id).with(auth.admin()))
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void postMortemValidation() throws Exception {
        long id = createIncident();
        resolve(id);

        mockMvc.perform(put("/api/incidents/{id}/postmortem", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"impact\": \"Etki\", \"resolution\": \"Çözüm\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.rootCause").exists());

        mockMvc.perform(put("/api/incidents/{id}/postmortem", id).with(auth.operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"impact": "E", "rootCause": "K", "resolution": "Ç",
                                 "actionItems": [{"description": "x", "ownerId": 999999}]}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/incidents/{id}/postmortem", id).with(auth.viewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"impact\": \"E\", \"rootCause\": \"K\", \"resolution\": \"Ç\"}"))
                .andExpect(status().isForbidden());
    }
}
