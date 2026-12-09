package com.opsflow.backend.service;

import com.opsflow.backend.dto.AuditEventResponse;
import com.opsflow.backend.dto.PageResponse;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.AuditEvent;
import com.opsflow.backend.repository.AuditEventRepository;
import com.opsflow.backend.security.CurrentUser;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * FR-13: kritik işlemler aktör ve zaman bilgisiyle kaydedilir.
 * record() çağıranın transaction'ına katılır: işlem geri alınırsa audit kaydı da alınır.
 */
@Service
public class AuditService {

    private static final int MAX_DETAILS = 1000;

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    @Transactional
    public void record(CurrentUser actor, AuditAction action,
                       String entityType, Long entityId, String details) {
        auditEventRepository.save(new AuditEvent(
                actor == null ? null : actor.id(),
                actor == null ? null : actor.email(),
                action, entityType, entityId, truncate(details)));
    }

    // Asıl işlem başarısız olsa da kalması gereken kayıtlar için (ör. hatalı giriş denemesi)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependently(CurrentUser actor, AuditAction action,
                                    String entityType, Long entityId, String details) {
        record(actor, action, entityType, entityId, details);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditEventResponse> search(Long actorId, AuditAction action,
                                                   String entityType, Long entityId,
                                                   LocalDateTime from, LocalDateTime to,
                                                   int page, int size) {

        Specification<AuditEvent> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (actorId != null) {
                predicates.add(cb.equal(root.get("actorId"), actorId));
            }
            if (action != null) {
                predicates.add(cb.equal(root.get("action"), action));
            }
            if (entityType != null) {
                predicates.add(cb.equal(root.get("entityType"), entityType));
            }
            if (entityId != null) {
                predicates.add(cb.equal(root.get("entityId"), entityId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Sort newestFirst = Sort.by(Sort.Direction.DESC, AuditEvent::getCreatedAt, AuditEvent::getId);

        return PageResponse.from(
                auditEventRepository.findAll(spec, PageResponse.request(page, size, newestFirst)),
                AuditEventResponse::from);
    }

    private static String truncate(String text) {
        if (text == null || text.length() <= MAX_DETAILS) {
            return text;
        }
        return text.substring(0, MAX_DETAILS - 3) + "...";
    }
}
