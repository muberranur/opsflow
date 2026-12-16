package com.opsflow.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * opsflow.demo.* ayarları: herkese açık canlı demo.
 *
 * @param enabled açıksa ilk açılışta örnek veri yüklenir ve şifresiz demo girişi çalışır
 * @param email   demo girişinde kullanılan OPERATOR hesabı
 * @param selfUrl API'nin dışarıdan erişilen adresi (demo verisindeki "opsflow-api" servisi)
 */
@ConfigurationProperties(prefix = "opsflow.demo")
public record DemoProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("demo@opsflow.dev") String email,
        @DefaultValue("http://localhost:8080") String selfUrl
) {
}
