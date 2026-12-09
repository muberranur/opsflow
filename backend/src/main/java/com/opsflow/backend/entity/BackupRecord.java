package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "backup_records")
public class BackupRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 100)
    private String target;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BackupStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private Long sizeBytes;

    @Column(length = 500)
    private String location;

    @Column(length = 2000)
    private String message;

    private LocalDateTime restoreTestedAt;

    private Boolean restoreSucceeded;

    @Column(length = 2000)
    private String restoreNotes;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected BackupRecord() {
    }

    public BackupRecord(String target, BackupStatus status, LocalDateTime startedAt) {
        this.target = target;
        this.status = status;
        this.startedAt = startedAt;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void recordRestoreTest(boolean succeeded, String notes) {
        this.restoreTestedAt = LocalDateTime.now();
        this.restoreSucceeded = succeeded;
        this.restoreNotes = notes;
    }

    public Long getId() {
        return id;
    }

    public String getTarget() {
        return target;
    }

    public BackupStatus getStatus() {
        return status;
    }

    public void setStatus(BackupStatus status) {
        this.status = status;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(Long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getRestoreTestedAt() {
        return restoreTestedAt;
    }

    public Boolean getRestoreSucceeded() {
        return restoreSucceeded;
    }

    public String getRestoreNotes() {
        return restoreNotes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
