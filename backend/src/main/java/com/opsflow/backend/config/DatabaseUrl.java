package com.opsflow.backend.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Bulut sağlayıcılarının (Neon, Render, Heroku...) verdiği tek satırlık
 * {@code DATABASE_URL} adresini Spring'in datasource ayarlarına çevirir:
 *
 * <pre>
 * postgresql://kullanici:sifre@host/veritabani?sslmode=require
 *   -> spring.datasource.url      = jdbc:postgresql://host/veritabani?sslmode=require
 *      spring.datasource.username = kullanici
 *      spring.datasource.password = sifre
 * </pre>
 *
 * Böylece kullanıcı adresi parçalara ayırmadan olduğu gibi yapıştırabilir.
 * DB_URL tanımlıysa o önceliklidir (yerel Docker Compose kurulumu onu kullanır).
 */
public final class DatabaseUrl {

    // PostgreSQL JDBC sürücüsünün tanımadığı, libpq'ya özgü parametreler
    private static final Set<String> UNSUPPORTED_PARAMS = Set.of("channel_binding");

    private DatabaseUrl() {
    }

    /** Ortam değişkenlerine bakar; DATABASE_URL varsa ve DB_URL yoksa sistem özelliklerini ayarlar. */
    public static void applyFromEnvironment() {
        String dbUrl = System.getenv("DB_URL");
        String databaseUrl = System.getenv("DATABASE_URL");
        if ((dbUrl == null || dbUrl.isBlank()) && databaseUrl != null && !databaseUrl.isBlank()) {
            toSpringProperties(databaseUrl).forEach(System::setProperty);
        }
    }

    public static Map<String, String> toSpringProperties(String databaseUrl) {

        URI uri = URI.create(databaseUrl.trim());
        String scheme = uri.getScheme();
        if (!"postgres".equals(scheme) && !"postgresql".equals(scheme)) {
            throw new IllegalArgumentException(
                    "DATABASE_URL postgres:// veya postgresql:// ile başlamalı.");
        }

        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
        if (uri.getPort() != -1) {
            jdbc.append(':').append(uri.getPort());
        }
        jdbc.append(uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/postgres" : uri.getRawPath());

        String query = uri.getRawQuery() == null ? "" : Arrays.stream(uri.getRawQuery().split("&"))
                .filter(param -> !param.isBlank())
                .filter(param -> !UNSUPPORTED_PARAMS.contains(param.split("=", 2)[0]))
                .collect(Collectors.joining("&"));
        if (!query.isEmpty()) {
            jdbc.append('?').append(query);
        }

        Map<String, String> properties = new LinkedHashMap<>();
        properties.put("spring.datasource.url", jdbc.toString());

        String userInfo = uri.getRawUserInfo();
        if (userInfo != null) {
            String[] parts = userInfo.split(":", 2);
            properties.put("spring.datasource.username", decode(parts[0]));
            if (parts.length > 1) {
                properties.put("spring.datasource.password", decode(parts[1]));
            }
        }
        return properties;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
