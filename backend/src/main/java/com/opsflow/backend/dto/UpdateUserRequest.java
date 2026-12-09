package com.opsflow.backend.dto;

import com.opsflow.backend.entity.Role;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * PATCH isteği (yalnızca Admin): yalnızca gönderilen alanlar güncellenir.
 * password gönderilirse şifre sıfırlanır.
 */
public record UpdateUserRequest(

        @Size(max = 100, message = "Ad en fazla 100 karakter olabilir.")
        @Pattern(regexp = "(?s).*\\S.*", message = "Ad boş olamaz.")
        String name,

        Role role,

        Boolean enabled,

        @Size(min = 8, max = 72, message = "Şifre 8-72 karakter arasında olmalıdır.")
        String password
) {
}
