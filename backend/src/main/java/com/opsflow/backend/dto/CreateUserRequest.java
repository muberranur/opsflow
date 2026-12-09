package com.opsflow.backend.dto;

import com.opsflow.backend.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(

        @NotBlank(message = "Ad boş olamaz.")
        @Size(max = 100, message = "Ad en fazla 100 karakter olabilir.")
        String name,

        @NotBlank(message = "E-posta boş olamaz.")
        @Email(message = "Geçerli bir e-posta adresi girin.")
        @Size(max = 254, message = "E-posta en fazla 254 karakter olabilir.")
        String email,

        // BCrypt en fazla 72 baytı dikkate alır
        @NotBlank(message = "Şifre boş olamaz.")
        @Size(min = 8, max = 72, message = "Şifre 8-72 karakter arasında olmalıdır.")
        String password,

        @NotNull(message = "Rol seçilmelidir.")
        Role role
) {
}
