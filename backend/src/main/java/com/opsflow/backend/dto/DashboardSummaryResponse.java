package com.opsflow.backend.dto;

import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.IncidentPriority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Overview ekranı için tek istekte genel durum.
 * Bir bölüm hesaplanamazsa null döner ve adı errors listesine eklenir (NFR-03):
 * bir sorun dashboard'un tamamını kullanılamaz hale getirmez.
 */
public record DashboardSummaryResponse(
        ServicesSummary services,
        AlertsSummary alerts,
        IncidentsSummary incidents,
        Map<SloResponse.State, Long> slo,
        List<BackupSummaryResponse> backups,
        List<String> errors,
        LocalDateTime generatedAt
) {

    // Yalnızca aktif (enabled) servisler sayılır
    public record ServicesSummary(long enabled, long disabled, Map<HealthStatus, Long> byStatus) {
    }

    public record AlertsSummary(long active, Map<AlertSeverity, Long> activeBySeverity,
                                List<AlertResponse> recentActive) {
    }

    public record IncidentsSummary(long open, Map<IncidentPriority, Long> openByPriority) {
    }
}
