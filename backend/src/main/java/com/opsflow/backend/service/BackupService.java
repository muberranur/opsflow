package com.opsflow.backend.service;

import com.opsflow.backend.dto.BackupRecordResponse;
import com.opsflow.backend.dto.BackupSummaryResponse;
import com.opsflow.backend.dto.CreateBackupRecordRequest;
import com.opsflow.backend.dto.PageResponse;
import com.opsflow.backend.dto.UpdateBackupRecordRequest;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.BackupRecord;
import com.opsflow.backend.entity.BackupStatus;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.BackupRecordRepository;
import com.opsflow.backend.security.CurrentUser;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Yedekleme çalışmalarının kaydı (FR-15). Yedeği OpsFlow almaz; yedekleme betiği
 * sonucu bildirir (bkz. scripts/backup-postgres.sh), OpsFlow takip eder ve gösterir.
 */
@Service
public class BackupService {

    static final String ENTITY_TYPE = "BACKUP";

    private final BackupRecordRepository backupRepository;
    private final AuditService auditService;

    public BackupService(BackupRecordRepository backupRepository, AuditService auditService) {
        this.backupRepository = backupRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<BackupRecordResponse> search(String target, BackupStatus status,
                                                     int page, int size) {
        Specification<BackupRecord> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (target != null && !target.isBlank()) {
                predicates.add(cb.equal(root.get("target"), target.trim()));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Sort newestFirst = Sort.by(Sort.Direction.DESC, BackupRecord::getStartedAt, BackupRecord::getId);
        return PageResponse.from(
                backupRepository.findAll(spec, PageResponse.request(page, size, newestFirst)),
                BackupRecordResponse::from);
    }

    @Transactional(readOnly = true)
    public List<BackupSummaryResponse> summary() {
        LocalDateTime now = LocalDateTime.now();
        return backupRepository.findTargets().stream().map(target -> {
            BackupRecord lastRun = backupRepository
                    .findFirstByTargetOrderByStartedAtDescIdDesc(target).orElse(null);
            BackupRecord lastSuccess = backupRepository
                    .findFirstByTargetAndStatusOrderByStartedAtDescIdDesc(target, BackupStatus.SUCCEEDED)
                    .orElse(null);
            BackupRecord lastRestore = backupRepository
                    .findFirstByTargetAndRestoreTestedAtIsNotNullOrderByRestoreTestedAtDesc(target)
                    .orElse(null);

            Double hours = null;
            if (lastSuccess != null) {
                LocalDateTime end = lastSuccess.getFinishedAt() != null
                        ? lastSuccess.getFinishedAt() : lastSuccess.getStartedAt();
                hours = Math.round(Duration.between(end, now).toMinutes() / 6.0) / 10.0;
            }

            return new BackupSummaryResponse(target, toResponse(lastRun), toResponse(lastSuccess),
                    hours, toResponse(lastRestore));
        }).toList();
    }

    // actor null: yedekleme betiği entegrasyon token'ıyla bildirdi
    @Transactional
    public BackupRecordResponse record(CreateBackupRecordRequest request, CurrentUser actor) {

        validateTimes(request.status(), request.startedAt(), request.finishedAt());

        BackupRecord record = new BackupRecord(request.target().trim(), request.status(),
                request.startedAt());
        record.setFinishedAt(request.finishedAt());
        record.setSizeBytes(request.sizeBytes());
        record.setLocation(request.location());
        record.setMessage(request.message());

        BackupRecord saved = backupRepository.save(record);

        auditService.record(actor, AuditAction.BACKUP_RECORDED, ENTITY_TYPE, saved.getId(),
                "target=" + saved.getTarget() + ", status=" + saved.getStatus());

        return BackupRecordResponse.from(saved);
    }

    @Transactional
    public BackupRecordResponse update(Long id, UpdateBackupRecordRequest request, CurrentUser actor) {

        BackupRecord record = backupRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Yedekleme kaydı bulunamadı."));
        List<String> changes = new ArrayList<>();

        if (request.status() != null && request.status() != record.getStatus()) {
            changes.add("status: " + record.getStatus() + " -> " + request.status());
            record.setStatus(request.status());
        }
        if (request.finishedAt() != null) {
            record.setFinishedAt(request.finishedAt());
        } else if (record.getStatus() != BackupStatus.RUNNING && record.getFinishedAt() == null) {
            record.setFinishedAt(LocalDateTime.now());
        }
        if (request.sizeBytes() != null) {
            record.setSizeBytes(request.sizeBytes());
        }
        if (request.message() != null) {
            record.setMessage(request.message());
        }
        if (request.restoreSucceeded() != null) {
            if (record.getStatus() != BackupStatus.SUCCEEDED) {
                throw ApiException.conflict("Geri yükleme testi yalnızca başarılı yedek için kaydedilir.");
            }
            changes.add("restoreTest: " + (request.restoreSucceeded() ? "succeeded" : "failed"));
            record.recordRestoreTest(request.restoreSucceeded(), request.restoreNotes());
        }
        validateTimes(record.getStatus(), record.getStartedAt(), record.getFinishedAt());

        BackupRecord saved = backupRepository.saveAndFlush(record);

        if (!changes.isEmpty()) {
            auditService.record(actor, AuditAction.BACKUP_UPDATED, ENTITY_TYPE, id,
                    String.join(", ", changes));
        }
        return BackupRecordResponse.from(saved);
    }

    private static void validateTimes(BackupStatus status, LocalDateTime startedAt,
                                      LocalDateTime finishedAt) {
        if (finishedAt != null && finishedAt.isBefore(startedAt)) {
            throw ApiException.badRequest("Bitiş zamanı başlangıçtan önce olamaz.");
        }
        if (status == BackupStatus.RUNNING && finishedAt != null) {
            throw ApiException.badRequest("Devam eden (RUNNING) yedeğin bitiş zamanı olamaz.");
        }
    }

    private static BackupRecordResponse toResponse(BackupRecord record) {
        return record == null ? null : BackupRecordResponse.from(record);
    }
}
