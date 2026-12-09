package com.opsflow.backend.dto;

import com.opsflow.backend.entity.IncidentPriority;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Tüm alanlar isteğe bağlı: boş bırakılanlar alarmdan doldurulur
 * (başlık, açıklama, önem derecesine göre öncelik).
 */
public record CreateIncidentFromAlertRequest(
        @Size(max = 200, message = "Incident başlığı en fazla 200 karakter olabilir.")
        String title,
        IncidentPriority priority,
        @Positive(message = "Sorumlu kullanıcı ID'si pozitif olmalıdır.")
        Long assigneeId
) {
}
