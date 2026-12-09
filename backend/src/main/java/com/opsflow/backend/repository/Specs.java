package com.opsflow.backend.repository;

import java.util.Locale;

/**
 * Filtre sorguları için yardımcılar.
 */
public final class Specs {

    public static final char LIKE_ESCAPE = '\\';

    private Specs() {
    }

    // Kullanıcının yazdığı % ve _ karakterleri joker karakter olarak yorumlanmasın
    public static String containsPattern(String text) {
        String escaped = text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }
}
