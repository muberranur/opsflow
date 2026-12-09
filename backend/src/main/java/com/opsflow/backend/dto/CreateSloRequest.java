package com.opsflow.backend.dto;

import com.opsflow.backend.entity.SliType;
import jakarta.validation.constraints.*;

public record CreateSloRequest(
        @NotNull(message = "Servis seçilmelidir.")
        Long serviceId,

        @NotBlank(message = "SLO adı boş olamaz.")
        @Size(max = 100, message = "SLO adı en fazla 100 karakter olabilir.")
        String name,

        @NotNull(message = "SLI türü seçilmelidir.")
        SliType sliType,

        @NotNull(message = "Hedef yüzde belirtilmelidir.")
        @DecimalMin(value = "50", message = "Hedef en az %50 olmalıdır.")
        @DecimalMax(value = "99.999", message = "Hedef en fazla %99.999 olabilir.")
        Double targetPercent,

        @NotNull(message = "Ölçüm penceresi (gün) belirtilmelidir.")
        @Min(value = 1, message = "Ölçüm penceresi en az 1 gün olmalıdır.")
        @Max(value = 90, message = "Ölçüm penceresi en fazla 90 gün olabilir.")
        Integer windowDays,

        @Positive(message = "Gecikme eşiği pozitif olmalıdır.")
        Long latencyThresholdMs,

        @Size(max = 1000, message = "Açıklama en fazla 1000 karakter olabilir.")
        String description
) {
}
