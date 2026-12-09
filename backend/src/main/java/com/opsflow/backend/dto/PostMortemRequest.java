package com.opsflow.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Post-mortem kaydı (FR-11). Her kayıtta tamamı gönderilir (aksiyon listesi dahil).
 */
public record PostMortemRequest(
        @Size(max = 4000, message = "Özet en fazla 4000 karakter olabilir.")
        String summary,

        @NotBlank(message = "Etki (impact) boş olamaz.")
        String impact,

        @NotBlank(message = "Kök neden boş olamaz.")
        String rootCause,

        @NotBlank(message = "Çözüm boş olamaz.")
        String resolution,

        String lessonsLearned,

        @Size(max = 50, message = "En fazla 50 aksiyon maddesi eklenebilir.")
        List<@Valid ActionItemRequest> actionItems
) {

    public record ActionItemRequest(
            @NotBlank(message = "Aksiyon açıklaması boş olamaz.")
            @Size(max = 500, message = "Aksiyon açıklaması en fazla 500 karakter olabilir.")
            String description,

            @Positive(message = "Sorumlu kullanıcı ID'si pozitif olmalıdır.")
            Long ownerId,

            LocalDate dueDate,

            // Gönderilmezse false
            Boolean done
    ) {
    }
}
