package com.opsflow.backend.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseUrlTest {

    @Test
    void convertsNeonUrlAndDropsUnsupportedParams() {
        Map<String, String> props = DatabaseUrl.toSpringProperties(
                "postgresql://neondb_owner:p%40ss+w0rd@ep-cool-1.c-2.eu-central-1.aws.neon.tech/neondb"
                        + "?sslmode=require&channel_binding=require");

        assertThat(props)
                .containsEntry("spring.datasource.url",
                        "jdbc:postgresql://ep-cool-1.c-2.eu-central-1.aws.neon.tech/neondb?sslmode=require")
                .containsEntry("spring.datasource.username", "neondb_owner")
                .containsEntry("spring.datasource.password", "p@ss+w0rd");
    }

    @Test
    void keepsPortAndWorksWithoutQuery() {
        assertThat(DatabaseUrl.toSpringProperties("postgres://u:p@db.example.com:6543/app"))
                .containsEntry("spring.datasource.url", "jdbc:postgresql://db.example.com:6543/app");
    }

    @Test
    void rejectsNonPostgresUrls() {
        assertThatThrownBy(() -> DatabaseUrl.toSpringProperties("mysql://u:p@h/db"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
