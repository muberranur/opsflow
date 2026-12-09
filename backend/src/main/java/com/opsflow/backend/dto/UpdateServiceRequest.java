package com.opsflow.backend.dto;

import com.opsflow.backend.entity.Environment;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * PATCH: yalnızca gönderilen alanlar güncellenir. enabled=false servisi pasife alır (FR-03).
 */
public record UpdateServiceRequest(

        @Size(max = 100, message = "Servis adı en fazla 100 karakter olabilir.")
        @Pattern(regexp = "(?s).*\\S.*", message = "Servis adı boş olamaz.")
        String name,

        Environment environment,

        @Size(max = 500, message = "Health URL en fazla 500 karakter olabilir.")
        @Pattern(regexp = "^https?://\\S+$", message = "Health URL http:// veya https:// ile başlamalıdır.")
        String healthUrl,

        @Size(max = 100, message = "Ekip adı en fazla 100 karakter olabilir.")
        String ownerTeam,

        String description,

        Boolean enabled
) {
}
