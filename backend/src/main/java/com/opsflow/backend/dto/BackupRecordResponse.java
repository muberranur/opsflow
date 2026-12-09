package com.opsflow.backend.dto;

import com.opsflow.backend.entity.BackupRecord;
import com.opsflow.backend.entity.BackupStatus;

import java.time.Duration;
import java.time.LocalDateTime;

public record BackupRecordResponse(
        Long id,
        String target,
        BackupStatus status,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        Long durationSeconds,
        Long sizeBytes,
        String location,
        String message,
        LocalDateTime restoreTestedAt,
        Boolean restoreSucceeded,
        String restoreNotes
) {

    public static BackupRecordResponse from(BackupRecord record) {
        Long duration = record.getFinishedAt() == null ? null
                : Duration.between(record.getStartedAt(), record.getFinishedAt()).toSeconds();
        return new BackupRecordResponse(record.getId(), record.getTarget(), record.getStatus(),
                record.getStartedAt(), record.getFinishedAt(), duration, record.getSizeBytes(),
                record.getLocation(), record.getMessage(), record.getRestoreTestedAt(),
                record.getRestoreSucceeded(), record.getRestoreNotes());
    }
}
