package com.opsflow.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Prometheus Alertmanager webhook gövdesi (version 4). Yalnızca kullanılan alanlar.
 * https://prometheus.io/docs/alerting/latest/configuration/#webhook_config
 */
public record AlertmanagerWebhook(
        String status,
        List<Item> alerts
) {

    public record Item(
            // "firing" veya "resolved"
            String status,
            Map<String, String> labels,
            Map<String, String> annotations,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            String fingerprint
    ) {

        public String label(String name) {
            return labels == null ? null : labels.get(name);
        }

        public String annotation(String name) {
            return annotations == null ? null : annotations.get(name);
        }
    }
}
