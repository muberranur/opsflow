
package com.opsflow.backend.entity;

import java.util.EnumSet;

public enum IncidentStatus {
    OPEN,
    ACKNOWLEDGED,
    IN_PROGRESS,
    RESOLVED,
    CLOSED;

    // Henüz çözülmemiş (açık) durumlar
    public static final EnumSet<IncidentStatus> OPEN_STATUSES =
            EnumSet.of(OPEN, ACKNOWLEDGED, IN_PROGRESS);

    // Olay çözülmüş sayılır mı? (resolvedAt alanını yönetmek için)
    public boolean isResolved() {
        return this == RESOLVED || this == CLOSED;
    }
}
