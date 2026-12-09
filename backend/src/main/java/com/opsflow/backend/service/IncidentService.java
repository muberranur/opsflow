package com.opsflow.backend.service;

import com.opsflow.backend.dto.AddIncidentNoteRequest;
import com.opsflow.backend.dto.CreateIncidentRequest;
import com.opsflow.backend.dto.IncidentResponse;
import com.opsflow.backend.dto.IncidentUpdateResponse;
import com.opsflow.backend.dto.PageResponse;
import com.opsflow.backend.dto.UpdateIncidentRequest;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.Incident;
import com.opsflow.backend.entity.IncidentPriority;
import com.opsflow.backend.entity.IncidentStatus;
import com.opsflow.backend.entity.IncidentUpdate;
import com.opsflow.backend.entity.IncidentUpdateType;
import com.opsflow.backend.entity.User;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.IncidentRepository;
import com.opsflow.backend.repository.IncidentUpdateRepository;
import com.opsflow.backend.repository.Specs;
import com.opsflow.backend.repository.UserRepository;
import com.opsflow.backend.security.CurrentUser;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class IncidentService {

    static final String ENTITY_TYPE = "INCIDENT";

    private final IncidentRepository incidentRepository;
    private final IncidentUpdateRepository updateRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final MeterRegistry meterRegistry;

    public IncidentService(IncidentRepository incidentRepository,
                           IncidentUpdateRepository updateRepository,
                           UserRepository userRepository,
                           AuditService auditService,
                           MeterRegistry meterRegistry) {
        this.incidentRepository = incidentRepository;
        this.updateRepository = updateRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.meterRegistry = meterRegistry;
    }

    // Filtreli ve sayfalı liste (FR-14); en yeni olay önce
    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> searchIncidents(IncidentStatus status,
                                                         IncidentPriority priority,
                                                         Long assigneeId,
                                                         String query,
                                                         int page, int size) {

        Specification<Incident> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (assigneeId != null) {
                predicates.add(cb.equal(root.get("assigneeId"), assigneeId));
            }
            if (Specs.hasText(query)) {
                predicates.add(cb.like(cb.lower(root.get("title")),
                        Specs.containsPattern(query), Specs.LIKE_ESCAPE));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Sort newestFirst = Sort.by(Sort.Direction.DESC, Incident::getStartedAt, Incident::getId);

        return PageResponse.from(
                incidentRepository.findAll(spec, PageResponse.request(page, size, newestFirst)),
                IncidentResponse::from);
    }

    @Transactional(readOnly = true)
    public IncidentResponse getIncident(Long id) {
        return IncidentResponse.from(findIncident(id));
    }

    // Yeni olay her zaman OPEN durumunda başlar
    @Transactional
    public IncidentResponse createIncident(CreateIncidentRequest request, CurrentUser actor) {

        validateAssignee(request.getAssigneeId());

        Incident incident = new Incident(
                request.getTitle(),
                request.getDescription(),
                IncidentStatus.OPEN,
                request.getPriority()
        );
        incident.setAssigneeId(request.getAssigneeId());
        incident.setStartedAt(request.getStartedAt());

        Incident saved = incidentRepository.save(incident);

        auditService.record(actor, AuditAction.INCIDENT_CREATED, ENTITY_TYPE, saved.getId(),
                "title=" + saved.getTitle() + ", priority=" + saved.getPriority());

        addTimeline(saved.getId(), IncidentUpdateType.CREATED,
                "Incident açıldı (öncelik: " + saved.getPriority() + ")", actor);
        if (saved.getAssigneeId() != null) {
            addTimeline(saved.getId(), IncidentUpdateType.ASSIGNMENT,
                    "Sorumlu: " + userLabel(saved.getAssigneeId()), actor);
        }

        // Prometheus: opsflow_incidents_created_total{priority="HIGH"}
        meterRegistry.counter("opsflow.incidents.created",
                "priority", saved.getPriority().name()).increment();

        return IncidentResponse.from(saved);
    }

    // Kısmi güncelleme: yalnızca istekte gönderilen alanlar değişir
    @Transactional
    public IncidentResponse updateIncident(Long id, UpdateIncidentRequest request,
                                           CurrentUser actor) {

        Incident incident = findIncident(id);
        List<String> changes = new ArrayList<>();

        if (request.getTitle() != null && !request.getTitle().equals(incident.getTitle())) {
            changes.add("title");
            incident.setTitle(request.getTitle());
        }
        if (request.getDescription() != null
                && !request.getDescription().equals(incident.getDescription())) {
            changes.add("description");
            incident.setDescription(request.getDescription());
        }
        if (request.getPriority() != null && request.getPriority() != incident.getPriority()) {
            changes.add(change("priority", incident.getPriority(), request.getPriority()));
            addTimeline(id, IncidentUpdateType.PRIORITY_CHANGE,
                    "Öncelik: " + incident.getPriority() + " -> " + request.getPriority(), actor);
            incident.setPriority(request.getPriority());
        }
        if (request.getAssigneeId() != null
                && !Objects.equals(request.getAssigneeId(), incident.getAssigneeId())) {
            validateAssignee(request.getAssigneeId());
            changes.add(change("assigneeId", incident.getAssigneeId(), request.getAssigneeId()));
            addTimeline(id, IncidentUpdateType.ASSIGNMENT,
                    "Sorumlu: " + userLabel(request.getAssigneeId()), actor);
            incident.setAssigneeId(request.getAssigneeId());
        }
        if (request.getStatus() != null && request.getStatus() != incident.getStatus()) {
            changes.add(change("status", incident.getStatus(), request.getStatus()));
            addTimeline(id, IncidentUpdateType.STATUS_CHANGE,
                    "Durum: " + incident.getStatus() + " -> " + request.getStatus(), actor);
            incident.changeStatus(request.getStatus());
        }
        // Durum değişikliğiyle birlikte yazılan not (ör. çözüm notu)
        if (Specs.hasText(request.getNote())) {
            addTimeline(id, IncidentUpdateType.NOTE, request.getNote().trim(), actor);
            auditService.record(actor, AuditAction.INCIDENT_NOTE_ADDED, ENTITY_TYPE, id, null);
        }

        // flush: @PreUpdate (updatedAt) yanıt oluşturulmadan önce çalışsın
        Incident saved = incidentRepository.saveAndFlush(incident);

        if (!changes.isEmpty()) {
            auditService.record(actor, AuditAction.INCIDENT_UPDATED, ENTITY_TYPE, id,
                    String.join(", ", changes));
        }

        return IncidentResponse.from(saved);
    }

    @Transactional
    public void deleteIncident(Long id, CurrentUser actor) {
        Incident incident = findIncident(id);
        incidentRepository.delete(incident);
        auditService.record(actor, AuditAction.INCIDENT_DELETED, ENTITY_TYPE, id,
                "title=" + incident.getTitle());
    }

    // Zaman çizelgesi: en eski kayıt önce
    @Transactional(readOnly = true)
    public List<IncidentUpdateResponse> getTimeline(Long id) {
        findIncident(id);
        return updateRepository.findByIncidentIdOrderByCreatedAtAscIdAsc(id).stream()
                .map(IncidentUpdateResponse::from)
                .toList();
    }

    // Müdahale adımı / gözlem notu
    @Transactional
    public IncidentUpdateResponse addNote(Long id, AddIncidentNoteRequest request,
                                          CurrentUser actor) {
        findIncident(id);
        IncidentUpdate update = addTimeline(id, IncidentUpdateType.NOTE,
                request.note().trim(), actor);
        auditService.record(actor, AuditAction.INCIDENT_NOTE_ADDED, ENTITY_TYPE, id, null);
        return IncidentUpdateResponse.from(update);
    }

    private IncidentUpdate addTimeline(Long incidentId, IncidentUpdateType type, String message,
                                       CurrentUser actor) {
        return updateRepository.save(new IncidentUpdate(incidentId, type, message,
                actor == null ? null : actor.id(), actor == null ? null : actor.email()));
    }

    private String userLabel(Long userId) {
        return userRepository.findById(userId)
                .map(user -> user.getName() + " <" + user.getEmail() + ">")
                .orElse("#" + userId);
    }

    Incident findIncident(Long id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Incident bulunamadı."));
    }

    // Sorumlu olarak yalnızca var olan ve aktif bir kullanıcı atanabilir
    private void validateAssignee(Long assigneeId) {
        if (assigneeId == null) {
            return;
        }
        boolean activeUser = userRepository.findById(assigneeId)
                .map(User::isEnabled)
                .orElse(false);
        if (!activeUser) {
            throw ApiException.badRequest("Sorumlu kullanıcı bulunamadı veya pasif.");
        }
    }

    static String change(String field, Object from, Object to) {
        return field + ": " + from + " -> " + to;
    }
}
