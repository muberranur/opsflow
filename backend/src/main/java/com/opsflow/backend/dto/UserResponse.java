package com.opsflow.backend.dto;

import com.opsflow.backend.entity.Role;
import com.opsflow.backend.entity.User;
import java.time.LocalDateTime;

// Şifre hash'i bilerek dahil edilmez
public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        boolean enabled,
        LocalDateTime createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt()
        );
    }
}
