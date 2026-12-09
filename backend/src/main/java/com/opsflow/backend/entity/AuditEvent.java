package com.opsflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Değiştirilemez kayıt: yalnızca oluşturulur, güncellenmez veya silinmez.
 */
@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Sistem işlemlerinde (ör. ilk admin oluşturma) null
    @Column(updatable = false)
    private Long actorId;

    // Kullanıcının e-postası sonradan değişse de kayıt anındaki hali korunur
    @Column(updatable = false, length = 254)
    private String actorEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 50)
    private AuditAction action;

    @Column(updatable = false, length = 50)
    private String entityType;

    @Column(updatable = false)
    private Long entityId;

    @Column(updatable = false, length = 1000)
    private String details;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected AuditEvent() {
    }

    public AuditEvent(Long actorId, String actorEmail, AuditAction action,
                      String entityType, Long entityId, String details) {
        this.actorId = actorId;
        this.actorEmail = actorEmail;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public Long getEntityId() {
        return entityId;
    }

    public String getDetails() {
        return details;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
