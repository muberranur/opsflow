package com.opsflow.backend.entity;

public enum IncidentUpdateType {
    CREATED,
    // Kullanıcının yazdığı not (müdahale adımı, çözüm notu vb.)
    NOTE,
    STATUS_CHANGE,
    PRIORITY_CHANGE,
    ASSIGNMENT
}
