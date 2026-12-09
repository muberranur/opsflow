package com.opsflow.backend.security;

import com.opsflow.backend.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * İsteği yapan kullanıcı. Controller metotlarına parametre olarak yazılınca
 * JWT'den otomatik doldurulur (bkz. CurrentUserArgumentResolver).
 */
public record CurrentUser(Long id, String email) {

    public static CurrentUser from(Jwt jwt) {
        try {
            return new CurrentUser(Long.valueOf(jwt.getSubject()), jwt.getClaimAsString("email"));
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Geçersiz kullanıcı token'ı.");
        }
    }
}
