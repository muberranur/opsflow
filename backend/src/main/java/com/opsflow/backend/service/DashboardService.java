package com.opsflow.backend.service;

import com.opsflow.backend.dto.DashboardSummaryResponse;
import com.opsflow.backend.dto.DashboardSummaryResponse.AlertsSummary;
import com.opsflow.backend.dto.DashboardSummaryResponse.IncidentsSummary;
import com.opsflow.backend.dto.DashboardSummaryResponse.ServicesSummary;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertStatus;
import com.opsflow.backend.entity.HealthStatus;
import com.opsflow.backend.entity.IncidentPriority;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.repository.AlertRepository;
import com.opsflow.backend.repository.IncidentRepository;
import com.opsflow.backend.repository.MonitoredServiceRepository;
import com.opsflow.backend.service.alert.AlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Overview ekranı özeti (GET /api/dashboard/summary).
 * Bilerek tek transaction kullanılmaz: her bölüm bağımsız hesaplanır,
 * biri hata verirse diğerleri yine döner (NFR-03).
 */
@Service
public class DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);
    private static final int RECENT_ALERTS = 5;

    private final MonitoredServiceRepository serviceRepository;
    private final AlertRepository alertRepository;
    private final IncidentRepository incidentRepository;
    private final AlertService alertService;
    private final SloService sloService;
    private final BackupService backupService;

    public DashboardService(MonitoredServiceRepository serviceRepository,
                            AlertRepository alertRepository,
                            IncidentRepository incidentRepository,
                            AlertService alertService,
                            SloService sloService,
                            BackupService backupService) {
        this.serviceRepository = serviceRepository;
        this.alertRepository = alertRepository;
        this.incidentRepository = incidentRepository;
        this.alertService = alertService;
        this.sloService = sloService;
        this.backupService = backupService;
    }

    public DashboardSummaryResponse summary() {
        List<String> errors = new ArrayList<>();

        return new DashboardSummaryResponse(
                section("services", errors, this::services),
                section("alerts", errors, this::alerts),
                section("incidents", errors, this::incidents),
                section("slo", errors, sloService::countByState),
                section("backups", errors, backupService::summary),
                errors,
                LocalDateTime.now());
    }

    private ServicesSummary services() {
        Map<HealthStatus, Long> byStatus = new EnumMap<>(HealthStatus.class);
        long enabled = 0;
        for (HealthStatus status : HealthStatus.values()) {
            long count = serviceRepository.countByEnabledTrueAndHealthStatus(status);
            byStatus.put(status, count);
            enabled += count;
        }
        return new ServicesSummary(enabled, serviceRepository.countByEnabledFalse(), byStatus);
    }

    private AlertsSummary alerts() {
        Map<AlertSeverity, Long> bySeverity = new EnumMap<>(AlertSeverity.class);
        long active = 0;
        for (AlertSeverity severity : AlertSeverity.values()) {
            long count = alertRepository.countBySeverityAndStatusIn(severity, AlertStatus.ACTIVE);
            bySeverity.put(severity, count);
            active += count;
        }
        return new AlertsSummary(active, bySeverity, alertService
                .search(null, null, null, null, true, null, 0, RECENT_ALERTS).content());
    }

    private IncidentsSummary incidents() {
        Map<IncidentPriority, Long> byPriority = new EnumMap<>(IncidentPriority.class);
        long open = 0;
        for (IncidentPriority priority : IncidentPriority.values()) {
            long count = incidentRepository.countByPriorityAndStatusIn(
                    priority, IncidentStatus.OPEN_STATUSES);
            byPriority.put(priority, count);
            open += count;
        }
        return new IncidentsSummary(open, byPriority);
    }

    private static <T> T section(String name, List<String> errors, Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (RuntimeException e) {
            log.error("Dashboard bölümü hesaplanamadı: section={}", name, e);
            errors.add(name);
            return null;
        }
    }
}
