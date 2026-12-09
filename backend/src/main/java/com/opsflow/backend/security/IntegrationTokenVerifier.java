package com.opsflow.backend.security;

import com.opsflow.backend.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Makineden makineye entegrasyonlar (Alertmanager webhook'u, yedekleme betiği) JWT alamaz;
 * bunun yerine paylaşılan bir token gönderirler:
 *
 *   Authorization: Token <INTEGRATION_TOKEN>
 *
 * "Bearer" yerine "Token" öneki kullanılır, böylece JWT doğrulayıcısı bu başlığı işlemez.
 * Token tanımlı değilse entegrasyon uç noktaları kapalıdır (fail closed).
 *
 * Interceptor olarak istek gövdesi okunmadan önce çalışır: token'sız istek
 * doğrulama hatası değil, doğrudan 401 alır.
 */
@Component
public class IntegrationTokenVerifier implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(IntegrationTokenVerifier.class);
    private static final int MIN_LENGTH = 16;

    private final byte[] expected;

    public IntegrationTokenVerifier(@Value("${opsflow.integration.token:}") String token) {
        if (token == null || token.isBlank()) {
            this.expected = null;
            log.info("INTEGRATION_TOKEN tanımlı değil: /api/integrations uç noktaları kapalı.");
        } else {
            if (token.length() < MIN_LENGTH) {
                throw new IllegalStateException(
                        "INTEGRATION_TOKEN en az " + MIN_LENGTH + " karakter olmalıdır.");
            }
            this.expected = ("Token " + token).getBytes(StandardCharsets.UTF_8);
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) {
        verify(request.getHeader(HttpHeaders.AUTHORIZATION));
        return true;
    }

    public void verify(String authorizationHeader) {
        if (expected == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Entegrasyonlar devre dışı: INTEGRATION_TOKEN tanımlanmamış.");
        }
        byte[] actual = authorizationHeader == null
                ? new byte[0] : authorizationHeader.getBytes(StandardCharsets.UTF_8);
        // Sabit süreli karşılaştırma: token zamanlama saldırısıyla tahmin edilemesin
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Geçersiz entegrasyon token'ı.");
        }
    }
}
