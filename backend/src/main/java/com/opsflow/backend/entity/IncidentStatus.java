
package com.opsflow.backend.entity;

public enum IncidentStatus {
    OPEN,
    ACKNOWLEDGED,
    IN_PROGRESS,
    RESOLVED,
    CLOSED;

    // Olay çözülmüş sayılır mı? (resolvedAt alanını yönetmek için)
    public boolean isResolved() {
        return this == RESOLVED || this == CLOSED;
    }
}
