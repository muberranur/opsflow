package com.opsflow.backend.entity;

/**
 * HEALTHY: 2xx yanıt, eşik süresinden hızlı
 * DEGRADED: 2xx yanıt ama yavaş
 * DOWN: hata kodu, zaman aşımı veya bağlantı hatası
 * UNKNOWN: henüz kontrol edilmedi veya servis pasif
 */
public enum HealthStatus {
    HEALTHY,
    DEGRADED,
    DOWN,
    UNKNOWN;

    // Kullanılabilirlik hesabında "ayakta" sayılır mı?
    public boolean isAvailable() {
        return this == HEALTHY || this == DEGRADED;
    }
}
