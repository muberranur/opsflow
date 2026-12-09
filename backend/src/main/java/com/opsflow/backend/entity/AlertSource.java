package com.opsflow.backend.entity;

public enum AlertSource {
    // OpsFlow'un kendi sağlık kontrolleri (ardışık DOWN, DEGRADED)
    HEALTH_CHECK,
    // Prometheus alert kuralları (Alertmanager webhook'u ile gelir)
    PROMETHEUS
}
