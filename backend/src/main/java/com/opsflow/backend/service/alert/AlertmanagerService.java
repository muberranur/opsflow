package com.opsflow.backend.service.alert;

import com.opsflow.backend.dto.AlertmanagerWebhook;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertSource;
import com.opsflow.backend.entity.MonitoredService;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Prometheus alert kurallarından gelen alarmları OpsFlow alarmlarına çevirir (FR-08).
 *
 * Etiket eşleştirmesi:
 *   labels.severity  -> critical | warning | info (yoksa WARNING)
 *   labels.service   -> OpsFlow servis envanterindeki ad (varsa alarm servise bağlanır)
 *   annotations.summary / description -> başlık / mesaj
 */
@Service
public class AlertmanagerService {

    private final AlertService alertService;
    private final MonitoredServiceRepository serviceRepository;

    public AlertmanagerService(AlertService alertService,
                               MonitoredServiceRepository serviceRepository) {
        this.alertService = alertService;
        this.serviceRepository = serviceRepository;
    }

    public record Result(int received, int raised, int resolved) {
    }

    @Transactional
    public Result process(AlertmanagerWebhook webhook) {

        if (webhook.alerts() == null) {
            return new Result(0, 0, 0);
        }

        int raised = 0;
        int resolved = 0;

        for (AlertmanagerWebhook.Item item : webhook.alerts()) {
            String fingerprint = "prometheus:" + fingerprint(item);

            if ("resolved".equalsIgnoreCase(item.status())) {
                if (alertService.resolveIfActive(fingerprint, toLocal(item.endsAt()))) {
                    resolved++;
                }
                continue;
            }

            String alertName = item.label("alertname");
            String summary = item.annotation("summary");
            String title = summary != null && !summary.isBlank() ? summary
                    : alertName != null ? alertName : "Prometheus alarmı";

            Long serviceId = item.label("service") == null ? null
                    : serviceRepository.findFirstByNameIgnoreCase(item.label("service"))
                            .map(MonitoredService::getId).orElse(null);

            alertService.raise(fingerprint, AlertSource.PROMETHEUS, severity(item.label("severity")),
                    title, message(item), serviceId, toLocal(item.startsAt()));
            raised++;
        }

        return new Result(webhook.alerts().size(), raised, resolved);
    }

    static AlertSeverity severity(String label) {
        if (label == null) {
            return AlertSeverity.WARNING;
        }
        return switch (label.trim().toLowerCase(Locale.ROOT)) {
            case "critical", "page", "high" -> AlertSeverity.CRITICAL;
            case "info", "none", "low" -> AlertSeverity.INFO;
            default -> AlertSeverity.WARNING;
        };
    }

    // Alertmanager fingerprint gönderir; göndermezse etiketlerden türetilir
    private static String fingerprint(AlertmanagerWebhook.Item item) {
        if (item.fingerprint() != null && !item.fingerprint().isBlank()) {
            return item.fingerprint();
        }
        Map<String, String> sorted = item.labels() == null ? Map.of() : new TreeMap<>(item.labels());
        return Integer.toHexString(sorted.toString().hashCode());
    }

    private static String message(AlertmanagerWebhook.Item item) {
        String description = item.annotation("description");
        String labels = item.labels() == null ? "" : "Etiketler: " + new TreeMap<>(item.labels());
        return description == null || description.isBlank() ? labels : description + "\n" + labels;
    }

    // Alertmanager "0001-01-01T00:00:00Z" gibi boş zamanlar da gönderebilir
    private static LocalDateTime toLocal(OffsetDateTime time) {
        if (time == null || time.getYear() < 2000) {
            return LocalDateTime.now();
        }
        return time.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}
