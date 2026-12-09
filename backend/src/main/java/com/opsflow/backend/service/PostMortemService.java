package com.opsflow.backend.service;

import com.opsflow.backend.dto.IncidentResponse;
import com.opsflow.backend.dto.PostMortemRequest;
import com.opsflow.backend.dto.PostMortemResponse;
import com.opsflow.backend.entity.ActionItem;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.Incident;
import com.opsflow.backend.entity.PostMortem;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.PostMortemRepository;
import com.opsflow.backend.repository.UserRepository;
import com.opsflow.backend.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * RCA / post-mortem (FR-11). Yalnızca çözülmüş (RESOLVED/CLOSED) incident için yazılır.
 * Kayıt idempotent'tir: tekrar gönderilen istek mevcut post-mortem'i günceller.
 */
@Service
public class PostMortemService {

    private final PostMortemRepository postMortemRepository;
    private final IncidentService incidentService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public PostMortemService(PostMortemRepository postMortemRepository,
                             IncidentService incidentService,
                             UserRepository userRepository,
                             AuditService auditService) {
        this.postMortemRepository = postMortemRepository;
        this.incidentService = incidentService;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PostMortemResponse get(Long incidentId) {
        Incident incident = incidentService.findIncident(incidentId);
        PostMortem postMortem = postMortemRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> ApiException.notFound("Bu incident için post-mortem yazılmamış."));
        return toResponse(postMortem, incident);
    }

    @Transactional
    public PostMortemResponse save(Long incidentId, PostMortemRequest request, CurrentUser actor) {

        Incident incident = incidentService.findIncident(incidentId);
        if (!incident.getStatus().isResolved()) {
            throw ApiException.conflict(
                    "Post-mortem yalnızca çözülmüş (RESOLVED/CLOSED) incident için yazılabilir.");
        }

        List<ActionItem> items = request.actionItems() == null ? List.of()
                : request.actionItems().stream()
                        .map(item -> new ActionItem(item.description().trim(), item.ownerId(),
                                item.dueDate(), Boolean.TRUE.equals(item.done())))
                        .toList();
        validateOwners(items);

        PostMortem postMortem = postMortemRepository.findByIncidentId(incidentId)
                .orElseGet(() -> new PostMortem(incidentId, actor.id()));
        boolean created = postMortem.getId() == null;

        postMortem.update(request.summary(), request.impact().trim(), request.rootCause().trim(),
                request.resolution().trim(), request.lessonsLearned(), items, actor.id());

        PostMortem saved = postMortemRepository.saveAndFlush(postMortem);

        auditService.record(actor, AuditAction.POSTMORTEM_SAVED, IncidentService.ENTITY_TYPE,
                incidentId, (created ? "created" : "updated") + ", actionItems=" + items.size());

        return toResponse(saved, incident);
    }

    private PostMortemResponse toResponse(PostMortem postMortem, Incident incident) {
        return PostMortemResponse.from(postMortem, IncidentResponse.from(incident),
                incidentService.getTimeline(incident.getId()));
    }

    private void validateOwners(List<ActionItem> items) {
        List<Long> ownerIds = items.stream().map(ActionItem::getOwnerId)
                .filter(Objects::nonNull).distinct().toList();
        if (userRepository.findAllById(ownerIds).size() != ownerIds.size()) {
            throw ApiException.badRequest("Aksiyon sorumlularından biri bulunamadı.");
        }
    }
}
