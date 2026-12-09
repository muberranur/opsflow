package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 200)
    private String fingerprint;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private AlertSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertStatus status = AlertStatus.OPEN;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String message;

    private Long serviceId;

    private Long incidentId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    private LocalDateTime acknowledgedAt;

    private Long acknowledgedBy;

    private LocalDateTime resolvedAt;

    private Long resolvedBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected Alert() {
    }

    public Alert(String fingerprint, AlertSource source, AlertSeverity severity,
                 String title, String message, Long serviceId, LocalDateTime startedAt) {
        this.fingerprint = fingerprint;
        this.source = source;
        this.severity = severity;
        this.title = title;
        this.message = message;
        this.serviceId = serviceId;
        this.startedAt = startedAt;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
        if (startedAt == null) {
            startedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void acknowledge(Long userId) {
        if (status != AlertStatus.OPEN) {
            throw new IllegalStateException("Yalnızca OPEN alarm onaylanabilir.");
        }
        status = AlertStatus.ACKNOWLEDGED;
        acknowledgedAt = LocalDateTime.now();
        acknowledgedBy = userId;
    }

    // userId null: kaynak sorun düzeldiği için otomatik çözüldü
    public void resolve(Long userId, LocalDateTime at) {
        if (status == AlertStatus.RESOLVED) {
            throw new IllegalStateException("Alarm zaten çözülmüş.");
        }
        status = AlertStatus.RESOLVED;
        resolvedAt = at == null ? LocalDateTime.now() : at;
        resolvedBy = userId;
    }

    public Long getId() {
        return id;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public AlertSource getSource() {
        return source;
    }

    public AlertSeverity getSeverity() {
        return severity;
    }

    public AlertStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(Long incidentId) {
        this.incidentId = incidentId;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getAcknowledgedAt() {
        return acknowledgedAt;
    }

    public Long getAcknowledgedBy() {
        return acknowledgedBy;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public Long getResolvedBy() {
        return resolvedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
