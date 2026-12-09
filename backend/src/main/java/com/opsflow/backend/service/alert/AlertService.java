package com.opsflow.backend.service.alert;

import com.opsflow.backend.dto.AlertResponse;
import com.opsflow.backend.dto.CreateIncidentFromAlertRequest;
import com.opsflow.backend.dto.CreateIncidentRequest;
import com.opsflow.backend.dto.IncidentResponse;
import com.opsflow.backend.dto.PageResponse;
import com.opsflow.backend.entity.Alert;
import com.opsflow.backend.entity.AlertSeverity;
import com.opsflow.backend.entity.AlertSource;
import com.opsflow.backend.entity.AlertStatus;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.AlertRepository;
import com.opsflow.backend.repository.Specs;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.AuditService;
import com.opsflow.backend.service.IncidentService;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Alarm üretimi (FR-08) ve yaşam döngüsü (FR-09).
 * Aynı fingerprint için aynı anda yalnızca bir aktif alarm bulunur; tekrar gelen
 * sinyaller yeni kayıt açmaz (alarm fırtınası olmasın).
 */
@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);
    private static final String ENTITY_TYPE = "ALERT";

    private final AlertRepository alertRepository;
    private final IncidentService incidentService;
    private final AuditService auditService;
    private final MeterRegistry meterRegistry;

    public AlertService(AlertRepository alertRepository,
                        IncidentService incidentService,
                        AuditService auditService,
                        MeterRegistry meterRegistry) {
        this.alertRepository = alertRepository;
        this.incidentService = incidentService;
        this.auditService = auditService;
        this.meterRegistry = meterRegistry;
    }

    // ?status=OPEN&severity=CRITICAL&source=HEALTH_CHECK&serviceId=3&active=true&q=disk
    @Transactional(readOnly = true)
    public PageResponse<AlertResponse> search(AlertStatus status, AlertSeverity severity,
                                              AlertSource source, Long serviceId,
                                              Boolean active, String query,
                                              int page, int size) {

        Specification<Alert> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("severity"), severity));
            }
            if (source != null) {
                predicates.add(cb.equal(root.get("source"), source));
            }
            if (serviceId != null) {
                predicates.add(cb.equal(root.get("serviceId"), serviceId));
            }
            if (active != null) {
                Predicate isActive = root.get("status").in(AlertStatus.ACTIVE);
                predicates.add(active ? isActive : cb.not(isActive));
            }
            if (Specs.hasText(query)) {
                predicates.add(cb.like(cb.lower(root.get("title")),
                        Specs.containsPattern(query), Specs.LIKE_ESCAPE));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Sort newestFirst = Sort.by(Sort.Direction.DESC, Alert::getStartedAt, Alert::getId);

        return PageResponse.from(
                alertRepository.findAll(spec, PageResponse.request(page, size, newestFirst)),
                AlertResponse::from);
    }

    @Transactional(readOnly = true)
    public AlertResponse get(Long id) {
        return AlertResponse.from(find(id));
    }

    @Transactional
    public AlertResponse changeStatus(Long id, AlertStatus target, CurrentUser actor) {

        Alert alert = find(id);
        AlertStatus previous = alert.getStatus();

        try {
            switch (target) {
                case ACKNOWLEDGED -> alert.acknowledge(actor.id());
                case RESOLVED -> alert.resolve(actor.id(), null);
                case OPEN -> throw ApiException.badRequest(
                        "Alarm yeniden açılamaz; sorun sürüyorsa yeni alarm oluşur.");
            }
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        }

        Alert saved = alertRepository.saveAndFlush(alert);

        auditService.record(actor,
                target == AlertStatus.ACKNOWLEDGED
                        ? AuditAction.ALERT_ACKNOWLEDGED : AuditAction.ALERT_RESOLVED,
                ENTITY_TYPE, id, "status: " + previous + " -> " + target);

        return AlertResponse.from(saved);
    }

    // Alarm müdahale gerektiriyorsa ondan incident açılır; açık alarm onaylanmış sayılır
    @Transactional
    public IncidentResponse createIncident(Long id, CreateIncidentFromAlertRequest request,
                                           CurrentUser actor) {

        Alert alert = find(id);
        if (alert.getIncidentId() != null) {
            throw ApiException.conflict(
                    "Bu alarm için zaten incident açılmış (#" + alert.getIncidentId() + ").");
        }

        CreateIncidentRequest incidentRequest = new CreateIncidentRequest();
        incidentRequest.setTitle(request != null && Specs.hasText(request.title())
                ? request.title().trim() : alert.getTitle());
        incidentRequest.setDescription(describe(alert));
        incidentRequest.setPriority(request != null && request.priority() != null
                ? request.priority() : alert.getSeverity().toIncidentPriority());
        incidentRequest.setAssigneeId(request == null ? null : request.assigneeId());
        incidentRequest.setStartedAt(alert.getStartedAt());

        IncidentResponse incident = incidentService.createIncident(incidentRequest, actor);

        alert.setIncidentId(incident.id());
        if (alert.getStatus() == AlertStatus.OPEN) {
            alert.acknowledge(actor.id());
        }
        alertRepository.save(alert);

        auditService.record(actor, AuditAction.ALERT_INCIDENT_CREATED, ENTITY_TYPE, id,
                "incidentId=" + incident.id());

        return incident;
    }

    /**
     * Sinyal geldiğinde çağrılır. Aynı fingerprint ile aktif alarm varsa onu döndürür,
     * yoksa yeni alarm açar.
     */
    @Transactional
    public Alert raise(String fingerprint, AlertSource source, AlertSeverity severity,
                       String title, String message, Long serviceId, LocalDateTime startedAt) {

        Optional<Alert> existing =
                alertRepository.findFirstByFingerprintAndStatusIn(fingerprint, AlertStatus.ACTIVE);
        if (existing.isPresent()) {
            return existing.get();
        }

        Alert alert = alertRepository.save(new Alert(fingerprint, source, severity,
                truncate(title, 200), truncate(message, 2000), serviceId, startedAt));

        log.warn("Alarm oluştu: id={} severity={} source={} title=\"{}\"",
                alert.getId(), severity, source, alert.getTitle());

        // Prometheus: opsflow_alerts_raised_total{source, severity}
        meterRegistry.counter("opsflow.alerts.raised",
                "source", source.name(), "severity", severity.name()).increment();

        return alert;
    }

    // Kaynak sorun düzeldiğinde aktif alarmı otomatik çözer; çözülen alarm yoksa false
    @Transactional
    public boolean resolveIfActive(String fingerprint, LocalDateTime at) {
        return alertRepository.findFirstByFingerprintAndStatusIn(fingerprint, AlertStatus.ACTIVE)
                .map(alert -> {
                    alert.resolve(null, at);
                    log.info("Alarm otomatik çözüldü: id={} title=\"{}\"",
                            alert.getId(), alert.getTitle());
                    return true;
                })
                .orElse(false);
    }

    // Pasife alınan servisin sağlık alarmları artık takip edilmez
    @Transactional
    public void resolveHealthAlerts(Long serviceId) {
        alertRepository.findByServiceIdAndSourceAndStatusIn(
                        serviceId, AlertSource.HEALTH_CHECK, AlertStatus.ACTIVE)
                .forEach(alert -> alert.resolve(null, null));
    }

    private Alert find(Long id) {
        return alertRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Alarm bulunamadı."));
    }

    private static String describe(Alert alert) {
        StringBuilder text = new StringBuilder("Alarm #").append(alert.getId())
                .append(" (").append(alert.getSource()).append(", ")
                .append(alert.getSeverity()).append(") üzerinden açıldı.");
        if (alert.getMessage() != null) {
            text.append("\n\n").append(alert.getMessage());
        }
        return text.toString();
    }

    private static String truncate(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
