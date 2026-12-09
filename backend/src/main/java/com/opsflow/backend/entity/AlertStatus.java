package com.opsflow.backend.entity;

import java.util.EnumSet;

/**
 * OPEN -> ACKNOWLEDGED -> RESOLVED. OPEN doğrudan RESOLVED olabilir; RESOLVED son durumdur.
 */
public enum AlertStatus {
    OPEN,
    ACKNOWLEDGED,
    RESOLVED;

    public static final EnumSet<AlertStatus> ACTIVE = EnumSet.of(OPEN, ACKNOWLEDGED);

    public boolean isActive() {
        return this != RESOLVED;
    }
}
