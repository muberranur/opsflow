package com.opsflow.backend.controller;

import com.opsflow.backend.config.DemoProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Herkese açık canlılık kontrolü: GET /api/health.
 * Hosting platformu (Render) uygulamanın ayakta olduğunu buradan anlar; arayüz de
 * giriş ekranında sunucunun uyanıp uyanmadığını ve demo modunun açık olup olmadığını
 * buradan öğrenir. Ayrıntılı sağlık bilgisi (veritabanı vb.) burada paylaşılmaz;
 * o bilgi yalnızca dışarıya kapalı actuator portundadır.
 */
@RestController
public class HealthController {

    private final DemoProperties demo;

    public HealthController(DemoProperties demo) {
        this.demo = demo;
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "demo", demo.enabled());
    }
}
