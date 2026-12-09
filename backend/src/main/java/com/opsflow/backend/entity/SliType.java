package com.opsflow.backend.entity;

public enum SliType {
    // İyi kontrol: HEALTHY veya DEGRADED (servis yanıt verdi)
    AVAILABILITY,
    // İyi kontrol: servis yanıt verdi ve yanıt süresi eşiğin altında
    LATENCY
}
