package com.opsflow.backend.dto;

/**
 * accessToken sonraki isteklerde "Authorization: Bearer <token>" başlığıyla gönderilir.
 * expiresIn: token'ın geçerlilik süresi (saniye).
 */
public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserResponse user
) {
}
