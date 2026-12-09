package com.opsflow.backend.entity;

public enum AlertSeverity {
    INFO,
    WARNING,
    CRITICAL;

    // Alarmdan incident açılırken varsayılan öncelik
    public IncidentPriority toIncidentPriority() {
        return switch (this) {
            case CRITICAL -> IncidentPriority.CRITICAL;
            case WARNING -> IncidentPriority.HIGH;
            case INFO -> IncidentPriority.MEDIUM;
        };
    }
}
