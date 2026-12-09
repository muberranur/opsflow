package com.opsflow.backend.entity;

/**
 * ADMIN: platformu ve kullanıcıları yönetir.
 * OPERATOR: günlük operasyonu yürütür (incident açar/günceller).
 * VIEWER: yalnızca okur; veri değiştiremez.
 */
public enum Role {
    ADMIN,
    OPERATOR,
    VIEWER
}
