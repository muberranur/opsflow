package com.opsflow.backend.dto;

import com.opsflow.backend.entity.Environment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateServiceRequest(

        @NotBlank(message = "Servis adı boş olamaz.")
        @Size(max = 100, message = "Servis adı en fazla 100 karakter olabilir.")
        String name,

        @NotNull(message = "Ortam seçilmelidir.")
        Environment environment,

        @NotBlank(message = "Health URL boş olamaz.")
        @Size(max = 500, message = "Health URL en fazla 500 karakter olabilir.")
        @Pattern(regexp = "^https?://\\S+$", message = "Health URL http:// veya https:// ile başlamalıdır.")
        String healthUrl,

        @Size(max = 100, message = "Ekip adı en fazla 100 karakter olabilir.")
        String ownerTeam,

        String description
) {
}
